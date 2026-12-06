package pe.sotomayor.creditos.reports.presentation.export;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import pe.sotomayor.creditos.reports.application.dto.response.OperationalReportPage;
import pe.sotomayor.creditos.reports.application.model.OperationalReport.CellType;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;

/**
 * Genera un libro de Excel con importes, porcentajes y fechas utilizables en fórmulas.
 *
 * @author DarwinG
 */
@Component
public class OperationalReportXlsxWriter {

    /**
     * Escribe el conjunto filtrado en una hoja de cálculo.
     */
    public byte[] write(String title, String period, OperationalReportPage report) throws IOException {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Reporte");
            sheet.createRow(0).createCell(0).setCellValue(title);
            sheet.createRow(1).createCell(0).setCellValue(period);

            var header = sheet.createRow(2);
            var bold = workbook.createFont();
            bold.setBold(true);
            var headerStyle = workbook.createCellStyle();
            headerStyle.setFont(bold);
            for (int i = 0; i < report.columns().size(); i++) {
                var column = report.columns().get(i);
                var cell = header.createCell(i);
                cell.setCellValue(column.label());
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, (column.type() == CellType.TEXT ? 28 : 22) * 256);
            }
            sheet.createFreezePane(0, 3);
            var dateStyle = style(workbook, "dd/mm/yyyy");
            var moneyStyle = style(workbook, "#,##0.00");
            var percentStyle = style(workbook, "0.00%");

            int rowNumber = 3;
            for (var values : report.rows()) {
                var row = sheet.createRow(rowNumber++);
                for (int i = 0; i < values.size(); i++) {
                    var type = report.columns().get(i).type();
                    switch (type) {
                        case TEXT -> row.createCell(i).setCellValue((String) values.get(i));
                        case DATE -> {
                            var cell = row.createCell(i);
                            var date = LocalDate.parse((String) values.get(i));
                            if (date.getYear() < 1900) {
                                cell.setCellValue(date.toString());
                            } else {
                                cell.setCellValue(date);
                                cell.setCellStyle(dateStyle);
                            }
                        }
                        case INTEGER -> row.createCell(i).setCellValue(((Number) values.get(i)).doubleValue());
                        case MONEY -> setNumeric(row, i, ((Number) values.get(i)).doubleValue(), moneyStyle);
                        case PERCENT -> setNumeric(row, i, ((Number) values.get(i)).doubleValue() / 100, percentStyle);
                    }
                }
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private CellStyle style(XSSFWorkbook workbook, String pattern) {
        var style = workbook.createCellStyle();
        style.setDataFormat(workbook.createDataFormat().getFormat(pattern));
        return style;
    }

    private void setNumeric(Row row, int index, double value, CellStyle style) {
        var cell = row.createCell(index);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }
}
