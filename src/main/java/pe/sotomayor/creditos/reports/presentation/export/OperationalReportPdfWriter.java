package pe.sotomayor.creditos.reports.presentation.export;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;
import pe.sotomayor.creditos.reports.application.dto.response.OperationalReportPage;
import pe.sotomayor.creditos.reports.application.model.OperationalReport.CellType;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Genera un PDF horizontal con encabezados repetidos y ajuste de texto por celda.
 *
 * @author DarwinG
 */
@Component
public class OperationalReportPdfWriter {

    private static final PDRectangle PAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float MARGIN = 30;
    private static final float CELL_PADDING = 4;
    private static final float FONT_SIZE = 9;
    private static final float LINE_HEIGHT = 12;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final Locale PERU = Locale.forLanguageTag("es-PE");
    private static final String FONT = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";

    /**
     * Escribe el conjunto filtrado en tantas páginas como sean necesarias.
     */
    public byte[] write(String title, String period, OperationalReportPage report) throws IOException {
        try (var document = new PDDocument(); var output = new ByteArrayOutputStream();
             var fontFile = Objects.requireNonNull(PDType0Font.class.getResourceAsStream(FONT))) {
            var font = PDType0Font.load(document, fontFile);
            float columnWidth = (PAGE.getWidth() - 2 * MARGIN) / report.columns().size();

            var labels = report.columns().stream().map(column -> column.label()).toList();
            var headers = rowLines(font, labels, columnWidth);
            var amountFormat = NumberFormat.getNumberInstance(PERU);
            amountFormat.setMinimumFractionDigits(2);
            amountFormat.setMaximumFractionDigits(2);

            int row = 0;
            List<List<String>> next = null;
            do {
                var page = new PDPage(PAGE);
                document.addPage(page);
                try (var content = new PDPageContentStream(document, page)) {
                    float y = PAGE.getHeight() - MARGIN;
                    text(content, font, title, MARGIN, y - 14, 16);
                    text(content, font, period, MARGIN, y - 32, 10);
                    text(content, font, "Página " + document.getNumberOfPages(), MARGIN, 16, 8);
                    content.setNonStrokingColor(0.89f, 0.93f, 0.96f);
                    content.addRect(MARGIN, y - 44 - height(headers), PAGE.getWidth() - 2 * MARGIN, height(headers));
                    content.fill();
                    content.setNonStrokingColor(0f, 0f, 0f);
                    y = drawRow(content, font, headers, columnWidth, y - 44);

                    if (report.rows().isEmpty()) {
                        text(content, font, "Sin resultados para los filtros seleccionados.", MARGIN, y - 18, 10);
                    }
                    while (row < report.rows().size()) {
                        if (next == null) {
                            var values = report.rows().get(row);
                            var formatted = new ArrayList<String>(values.size());
                            for (int i = 0; i < values.size(); i++) {
                                formatted.add(format(values.get(i), report.columns().get(i).type(), amountFormat));
                            }
                            next = rowLines(font, formatted, columnWidth);
                        }
                        if (y - height(next) < MARGIN) break;
                        y = drawRow(content, font, next, columnWidth, y);
                        next = null;
                        row++;
                    }
                }
            } while (row < report.rows().size());
            document.save(output);
            return output.toByteArray();
        }
    }

    private String format(Object value, CellType type, NumberFormat amounts) {
        return switch (type) {
            case DATE -> LocalDate.parse(value.toString()).format(DATE);
            case MONEY -> amounts.format(value);
            case PERCENT -> amounts.format(value) + " %";
            case TEXT, INTEGER -> value.toString();
        };
    }

    private List<List<String>> rowLines(PDType0Font font, List<String> cells, float width) throws IOException {
        var lines = new ArrayList<List<String>>(cells.size());
        for (String cell : cells) {
            lines.add(wrap(font, cell, width - 2 * CELL_PADDING));
        }
        return lines;
    }

    private List<String> wrap(PDType0Font font, String value, float width) throws IOException {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        float lineWidth = 0;
        String normalized = value.replaceAll("[\\p{Z}\\p{Cc}]+", " ").strip();
        for (int offset = 0; offset < normalized.length();) {
            int codePoint = normalized.codePointAt(offset);
            offset += Character.charCount(codePoint);
            String character = new String(Character.toChars(codePoint));
            float characterWidth;
            try {
                characterWidth = font.getStringWidth(character) * FONT_SIZE / 1000;
            } catch (IllegalArgumentException unsupportedGlyph) {
                character = "?";
                characterWidth = font.getStringWidth(character) * FONT_SIZE / 1000;
            }
            if (lineWidth + characterWidth > width && !line.isEmpty()) {
                lines.add(line.toString());
                line.setLength(0);
                lineWidth = 0;
            }
            line.append(character);
            lineWidth += characterWidth;
        }
        lines.add(line.toString());
        return lines;
    }

    private float height(List<List<String>> row) {
        return 2 * CELL_PADDING + LINE_HEIGHT * row.stream().mapToInt(List::size).max().orElse(1);
    }

    private float drawRow(PDPageContentStream content, PDType0Font font, List<List<String>> row,
                          float columnWidth, float y) throws IOException {
        for (int i = 0; i < row.size(); i++) {
            float x = MARGIN + i * columnWidth + CELL_PADDING;
            float baseline = y - CELL_PADDING - FONT_SIZE;
            for (String line : row.get(i)) {
                text(content, font, line, x, baseline, FONT_SIZE);
                baseline -= LINE_HEIGHT;
            }
        }
        float bottom = y - height(row);
        content.setStrokingColor(0.83f, 0.86f, 0.89f);
        content.moveTo(MARGIN, bottom);
        content.lineTo(PAGE.getWidth() - MARGIN, bottom);
        content.stroke();
        return bottom;
    }

    private void text(PDPageContentStream content, PDType0Font font, String value, float x, float y,
                      float size) throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(value);
        content.endText();
    }
}
