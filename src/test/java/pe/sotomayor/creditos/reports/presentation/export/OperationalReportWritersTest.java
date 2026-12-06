package pe.sotomayor.creditos.reports.presentation.export;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.junit.jupiter.api.Test;

import pe.sotomayor.creditos.reports.application.dto.response.OperationalReportPage;
import pe.sotomayor.creditos.reports.application.model.OperationalReport;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class OperationalReportWritersTest {

    @Test
    void writesRealExcelNumbersAndDatesAndKeepsUserTextOutOfFormulas() throws Exception {

        /* Arrange */

        var type = OperationalReport.PLACEMENTS;
        List<Object> row = List.of(
                "2026-11-19",
                "Central",
                "C-01",
                "=1+2",
                "MOTO",
                "PEN",
                new BigDecimal("3500.25"),
                500);
        var data = new OperationalReportPage(type.columns(), List.of(row), 1);

        /* Act */

        byte[] bytes = new OperationalReportXlsxWriter().write(type.title(), "Período de prueba", data);

        /* Assert */

        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getRow(2).getCell(6).getStringCellValue())
                    .isEqualTo("Monto financiado");
            assertThat(sheet.getRow(3).getCell(0).getLocalDateTimeCellValue().toLocalDate())
                    .isEqualTo(LocalDate.of(2026, 11, 19));
            assertThat(sheet.getRow(3).getCell(3).getCellType()).isEqualTo(CellType.STRING);
            assertThat(sheet.getRow(3).getCell(3).getStringCellValue()).isEqualTo("=1+2");
            assertThat(sheet.getRow(3).getCell(6).getNumericCellValue()).isEqualTo(3500.25);
        }
    }

    @Test
    void repeatsTheHeadersAndPreservesTheLastRowOfAMultipagePdf() throws Exception {

        /* Arrange */

        var type = OperationalReport.ADVISORS;
        List<List<Object>> rows = IntStream.rangeClosed(1, 70)
                .mapToObj(i -> List.<Object>of("Sucursal", "María Muñoz " + i, 6, 2, new BigDecimal("33.33")))
                .toList();
        var data = new OperationalReportPage(type.columns(), rows, rows.size());

        /* Act */

        byte[] bytes = new OperationalReportPdfWriter().write(type.title(), "Período de prueba", data);

        /* Assert */

        try (var document = Loader.loadPDF(bytes)) {
            assertThat(document.getNumberOfPages()).isGreaterThan(1);
            var lastPage = new PDFTextStripper();
            lastPage.setStartPage(document.getNumberOfPages());
            assertThat(lastPage.getText(document)).contains("Eficiencia de Asesores", "Aprobación (%)", "María Muñoz 70");
        }
    }
}
