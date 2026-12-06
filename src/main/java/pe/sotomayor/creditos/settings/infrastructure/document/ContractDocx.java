package pe.sotomayor.creditos.settings.infrastructure.document;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateValues;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Rellena campos del cuerpo del Word y expande la unica fila del Anexo A.
 *
 * @author DarwinG
 */
final class ContractDocx {

    private static final String MAIN = "word/document.xml";
    private static final String WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final String RELS = "http://schemas.openxmlformats.org/package/2006/relationships";
    private static final String TYPES = "http://schemas.openxmlformats.org/package/2006/content-types";
    private static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml";
    private static final String CONTENT_TYPES = "[Content_Types].xml";
    private static final int MAX_INFLATED_BYTES = 12 * 1024 * 1024;
    private static final int MAX_ENTRIES = 64;
    private static final Pattern FIELD = Pattern.compile("\\{\\{([A-Z][A-Z0-9_]{0,48})}}");
    private static final Pattern PART = Pattern.compile(
            "\\[Content_Types]\\.xml|_rels/\\.rels|docProps/(app|core)\\.xml"
                    + "|word/(document|styles|numbering|fontTable|settings|webSettings|footnotes"
                    + "|endnotes|header\\d+|footer\\d+)\\.xml"
                    + "|word/theme/theme\\d+\\.xml|word/_rels/(document|header\\d+|footer\\d+)\\.xml\\.rels"
                    + "|word/media/image\\d+\\.(png|jpg|jpeg)");
    private static final Set<String> UNSUPPORTED_WORD_ELEMENTS = Set.of(
            "altChunk", "object", "pict", "control", "attachedTemplate", "mailMerge", "subDoc", "fldSimple", "dataBinding",
            "commentRangeStart", "commentRangeEnd", "commentReference", "ins", "del", "moveFrom", "moveTo");
    private static final Set<String> ALLOWED_FIELDS = Set.of("PAGE", "NUMPAGES");

    byte[] fill(byte[] template, ContractTemplateValues values) {
        try {
            var archive = read(template);
            Document main = null;
            for (var part : archive.entrySet()) {
                if (part.getKey().startsWith("word/media/")) {
                    continue;
                }
                Document xml = parse(part.getValue());
                validatePart(part.getKey(), xml);
                if (part.getKey().equals(MAIN)) {
                    main = xml;
                }
            }
            if (main == null || !WORD.equals(main.getDocumentElement().getNamespaceURI())
                    || !"document".equals(main.getDocumentElement().getLocalName())) {
                throw invalid("The DOCX does not contain a Word document");
            }
            var fields = validateFields(main.getDocumentElement(), values);
            expandInstallments(fields, values.installments());
            for (Element paragraph : elements(main.getDocumentElement(), "p")) {
                replaceFields(paragraph, values.fields());
            }
            archive.put(MAIN, serialize(main));
            return write(archive);
        } catch (IOException | ParserConfigurationException | SAXException | TransformerException ex) {
            throw invalid("The DOCX package could not be read");
        }
    }

    private static Map<String, byte[]> read(byte[] bytes) throws IOException {
        Map<String, byte[]> parts = new LinkedHashMap<>();
        int remaining = MAX_INFLATED_BYTES;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                if (!PART.matcher(entry.getName()).matches() || parts.size() == MAX_ENTRIES
                        || parts.containsKey(entry.getName())) {
                    throw invalid("The DOCX contains an unsupported package part");
                }
                byte[] data = zip.readNBytes(remaining + 1);
                remaining -= data.length;
                if (remaining < 0) {
                    throw invalid("The expanded DOCX exceeds the supported size");
                }
                parts.put(entry.getName(), data);
            }
        }
        if (!parts.containsKey(CONTENT_TYPES) || !parts.containsKey("_rels/.rels")) {
            throw invalid("The file is not an OOXML document");
        }
        return parts;
    }

    private static Document parse(byte[] bytes) throws ParserConfigurationException, IOException, SAXException {
        var factory = DocumentBuilderFactory.newDefaultNSInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var builder = factory.newDocumentBuilder();
        builder.setErrorHandler(new DefaultHandler());
        return builder.parse(new ByteArrayInputStream(bytes));
    }

    private static void validatePart(String name, Document xml) {
        var root = xml.getDocumentElement();
        if (name.equals(CONTENT_TYPES)) {
            var overrides = root.getElementsByTagNameNS(TYPES, "Override");
            boolean wordDocument = false;
            for (int i = 0; i < overrides.getLength(); i++) {
                var override = (Element) overrides.item(i);
                if (("/" + MAIN).equals(override.getAttribute("PartName"))) {
                    wordDocument = DOCX.equals(override.getAttribute("ContentType"));
                }
            }
            if (!wordDocument) {
                throw invalid("Only macro-free Word documents are supported");
            }
        }
        if (name.endsWith(".rels")) {
            var relationships = root.getElementsByTagNameNS(RELS, "Relationship");
            if (!RELS.equals(root.getNamespaceURI()) || !"Relationships".equals(root.getLocalName())) {
                throw invalid("The DOCX contains an invalid relationship part");
            }
            for (int i = 0; i < relationships.getLength(); i++) {
                var relationship = (Element) relationships.item(i);
                String mode = relationship.getAttribute("TargetMode");
                String target = relationship.getAttribute("Target");
                if ((!mode.isEmpty() && !"Internal".equals(mode)) || target.isEmpty()
                        || target.contains(":") || target.contains("\\") || target.contains("%")
                        || target.startsWith("/") || target.contains("../")) {
                    throw invalid("The DOCX contains an unsupported relationship");
                }
            }
        }
        for (String element : UNSUPPORTED_WORD_ELEMENTS) {
            if (root.getElementsByTagNameNS(WORD, element).getLength() != 0) {
                throw invalid("The DOCX contains unsupported Word features");
            }
        }
        for (Element instruction : elements(root, "instrText")) {
            if (!ALLOWED_FIELDS.contains(instruction.getTextContent().strip())) {
                throw invalid("Only PAGE and NUMPAGES Word fields are supported");
            }
        }
        if (!name.equals(MAIN)) {
            for (Element paragraph : elements(root, "p")) {
                if (!fieldKeys(paragraph).isEmpty()) {
                    throw invalid("Template fields are only supported in the document body");
                }
            }
        }
    }

    private static Element validateFields(Element root, ContractTemplateValues values) {
        var scalar = new HashSet<String>();
        var rowFields = values.installments().isEmpty() ? Set.<String>of() : values.installments().getFirst().keySet();
        var foundRowFields = new HashSet<String>();
        Element prototype = null;
        for (Element paragraph : elements(root, "p")) {
            for (String key : fieldKeys(paragraph)) {
                if (values.fields().containsKey(key)) {
                    scalar.add(key);
                } else if (rowFields.contains(key)) {
                    Element row = parentRow(paragraph);
                    if (row == null || prototype != null && prototype != row || !foundRowFields.add(key)) {
                        throw invalid("Installment fields must occur exactly once in one table row");
                    }
                    prototype = row;
                } else {
                    throw invalid("The Word contains fields outside the selected template type");
                }
            }
        }
        var missing = new TreeSet<>(values.fields().keySet());
        missing.removeAll(scalar);
        var missingRow = new TreeSet<>(rowFields);
        missingRow.removeAll(foundRowFields);
        missing.addAll(missingRow);
        if (!missing.isEmpty()) {
            throw invalid("Missing DOCX fields: " + String.join(", ", missing));
        }
        return prototype;
    }

    private static Element parentRow(Element paragraph) {
        for (var node = paragraph.getParentNode(); node instanceof Element element; node = node.getParentNode()) {
            if (WORD.equals(element.getNamespaceURI()) && "tr".equals(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    private static List<String> fieldKeys(Element paragraph) {
        var text = paragraphText(elements(paragraph, "t"));
        var matcher = FIELD.matcher(text);
        var keys = new ArrayList<String>();
        while (matcher.find()) {
            keys.add(matcher.group(1));
        }
        String remainder = matcher.replaceAll("");
        if (remainder.contains("{{") || remainder.contains("}}")) {
            throw invalid("The DOCX contains a malformed template field");
        }
        return keys;
    }

    private static void expandInstallments(Element prototype, List<Map<String, String>> rows) {
        if (prototype == null) {
            return;
        }
        var table = prototype.getParentNode();
        for (var row : rows) {
            var clone = (Element) prototype.cloneNode(true);
            for (Element paragraph : elements(clone, "p")) {
                replaceFields(paragraph, row);
            }
            table.insertBefore(clone, prototype);
        }
        table.removeChild(prototype);
    }

    private static void replaceFields(Element paragraph, Map<String, String> values) {
        var runs = elements(paragraph, "t");
        String source = paragraphText(runs);
        var matcher = FIELD.matcher(source);
        var replacements = new ArrayList<Replacement>();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            if (value != null) {
                replacements.add(new Replacement(matcher.start(), matcher.end(), value));
            }
        }
        for (var replacement : replacements.reversed()) {
            int offset = 0;
            for (Element run : runs) {
                String text = run.getTextContent();
                int end = offset + text.length();
                if (offset < replacement.end() && end > replacement.start()) {
                    int from = Math.max(replacement.start() - offset, 0);
                    int to = Math.min(replacement.end() - offset, text.length());
                    String value = offset <= replacement.start() ? replacement.value() : "";
                    run.setTextContent(text.substring(0, from) + value + text.substring(to));
                    run.setAttributeNS(XMLConstants.XML_NS_URI, "xml:space", "preserve");
                }
                if (end >= replacement.end()) {
                    break;
                }
                offset = end;
            }
        }
    }

    private static String paragraphText(List<Element> runs) {
        var text = new StringBuilder();
        for (Element run : runs) {
            text.append(run.getTextContent());
        }
        return text.toString();
    }

    private static List<Element> elements(Element parent, String name) {
        var nodes = parent.getElementsByTagNameNS(WORD, name);
        var elements = new ArrayList<Element>(nodes.getLength());
        for (int i = 0; i < nodes.getLength(); i++) {
            elements.add((Element) nodes.item(i));
        }
        return elements;
    }

    private static byte[] serialize(Document document) throws TransformerException {
        var factory = TransformerFactory.newDefaultInstance();
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        var output = new ByteArrayOutputStream();
        factory.newTransformer().transform(new DOMSource(document), new StreamResult(output));
        return output.toByteArray();
    }

    private static byte[] write(Map<String, byte[]> parts) throws IOException {
        var output = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(output)) {
            for (var part : parts.entrySet()) {
                zip.putNextEntry(new ZipEntry(part.getKey()));
                zip.write(part.getValue());
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(ErrorCode.CONTRACT_TEMPLATE_INVALID, message);
    }

    private record Replacement(int start, int end, String value) {
    }
}
