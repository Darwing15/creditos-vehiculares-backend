package pe.sotomayor.creditos.settings.infrastructure.document;

import org.junit.jupiter.api.Test;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateValues;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class ContractDocxTest {

    private static final String CONTENT_TYPES = """
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Override PartName="/word/document.xml"
              ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
            """;
    private static final String ROOT_RELATIONSHIPS = """
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1"
                Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument"
                Target="word/document.xml"/>
            </Relationships>
            """;

    @Test
    void shouldPreserveTextAndRepeatRowsWhenTokensSpanMultipleRuns() throws IOException {
        /* Arrange */
        byte[] original = docx("""
                <w:p><w:r><w:rPr><w:b/></w:rPr><w:t xml:space="preserve">Titular {{CLI</w:t></w:r>
                  <w:r><w:t>ENTE}} / {{DNI}}.</w:t></w:r></w:p>
                <w:tbl><w:tr><w:tc><w:p><w:r><w:t>{{FECHA}}</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
                """, ROOT_RELATIONSHIPS);
        var sample = new ContractTemplateValues(Map.of("CLIENTE", "MARÍA DE MUESTRA", "DNI", "00000000"),
                java.util.List.of(Map.of("FECHA", "12/02/2027"), Map.of("FECHA", "12/03/2027")));

        /* Act */
        String filled = mainXml(new ContractDocx().fill(original, sample));

        /* Assert */
        assertThat(filled).contains("Titular MARÍA DE MUESTRA", " / 00000000.", "<w:b/>",
                        "12/02/2027", "12/03/2027")
                .doesNotContain("{{");
        assertThat(filled.split("<w:tr>", -1)).hasSize(3);
    }

    @Test
    void shouldRejectTemplateWhenARequiredFieldIsMissing() throws IOException {
        /* Arrange */
        byte[] original = docx("<w:p><w:r><w:t>{{CLIENTE}}</w:t></w:r></w:p>", ROOT_RELATIONSHIPS);
        var sample = new ContractTemplateValues(Map.of("CLIENTE", "MARÍA", "DNI", "00000000"), java.util.List.of());

        /* Act */
        var error = catchThrowableOfType(ValidationException.class, () -> new ContractDocx().fill(original, sample));

        /* Assert */
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_TEMPLATE_INVALID);
        assertThat(error).hasMessageContaining("DNI");
    }

    @Test
    void shouldRejectTemplateWhenItContainsAnExternalRelationship() throws IOException {
        /* Arrange */
        String relationship = ROOT_RELATIONSHIPS.replace("Target=\"word/document.xml\"",
                "Target=\"https://example.invalid/plantilla\" TargetMode=\"External\"");
        byte[] original = docx("<w:p><w:r><w:t>{{CLIENTE}}</w:t></w:r></w:p>", relationship);
        var sample = new ContractTemplateValues(Map.of("CLIENTE", "MARÍA"), java.util.List.of());

        /* Act */
        var error = catchThrowableOfType(ValidationException.class, () -> new ContractDocx().fill(original, sample));

        /* Assert */
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_TEMPLATE_INVALID);
        assertThat(error).hasMessageContaining("relationship");
    }

    @Test
    void shouldRejectTemplateWhenInstallmentFieldsSpanDifferentRows() throws IOException {
        /* Arrange */
        byte[] original = docx("""
                <w:tbl>
                  <w:tr><w:tc><w:p><w:r><w:t>{{FECHA}}</w:t></w:r></w:p></w:tc></w:tr>
                  <w:tr><w:tc><w:p><w:r><w:t>{{SALDO}}</w:t></w:r></w:p></w:tc></w:tr>
                </w:tbl>
                """, ROOT_RELATIONSHIPS);
        var sample = new ContractTemplateValues(Map.of(),
                java.util.List.of(Map.of("FECHA", "12/02/2027", "SALDO", "5,850.00")));

        /* Act */
        var error = catchThrowableOfType(ValidationException.class, () -> new ContractDocx().fill(original, sample));

        /* Assert */
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_TEMPLATE_INVALID);
        assertThat(error).hasMessageContaining("one table row");
    }

    private static byte[] docx(String body, String rels) throws IOException {
        var parts = Map.of(
                "[Content_Types].xml", CONTENT_TYPES,
                "_rels/.rels", rels,
                "word/document.xml", """
                        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                            <w:body>%s</w:body>
                        </w:document>
                        """.formatted(body));
        var output = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(output)) {
            for (var part : parts.entrySet()) {
                zip.putNextEntry(new ZipEntry(part.getKey()));
                zip.write(part.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }

    private static String mainXml(byte[] file) throws IOException {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(file))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().equals("word/document.xml")) {
                    return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new IllegalArgumentException("Missing document part");
    }
}
