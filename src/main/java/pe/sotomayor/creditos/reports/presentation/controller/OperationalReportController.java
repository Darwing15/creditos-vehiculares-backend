package pe.sotomayor.creditos.reports.presentation.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.sotomayor.creditos.reports.application.dto.response.OperationalReportPage;
import pe.sotomayor.creditos.reports.application.model.OperationalReport;
import pe.sotomayor.creditos.reports.application.usecase.GetOperationalReportUseCase;
import pe.sotomayor.creditos.reports.presentation.export.OperationalReportPdfWriter;
import pe.sotomayor.creditos.reports.presentation.export.OperationalReportXlsxWriter;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Expone vistas paginadas y descargas de los reportes operativos.
 *
 * @author DarwinG
 */
@RestController
@Validated
@RequestMapping("/api/reports/{report}")
@RequiredArgsConstructor
public class OperationalReportController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private final GetOperationalReportUseCase reports;
    private final OperationalReportXlsxWriter xlsx;
    private final OperationalReportPdfWriter pdf;

    /**
     * Devuelve la página solicitada con el total de filas filtradas.
     */
    @GetMapping
    public ResponseEntity<OperationalReportPage> page(
            @PathVariable OperationalReport report,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reports.page(report, from, to, page, size));
    }

    /**
     * Descarga todas las filas del filtro activo en el formato solicitado.
     *
     * @throws IOException si no se puede generar el documento
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @PathVariable OperationalReport report,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam ExportFormat format) throws IOException {
        var data = reports.export(report, from, to);
        String period = from == null
                ? "Al " + to.format(DATE)
                : "Del " + from.format(DATE) + " al " + to.format(DATE);
        boolean excel = format == ExportFormat.XLSX;
        byte[] bytes = excel ? xlsx.write(report.title(), period, data) : pdf.write(report.title(), period, data);
        String filename = "reporte-" + report.name().toLowerCase(Locale.ROOT) + "-" + to
                + "." + format.name().toLowerCase(Locale.ROOT);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(excel ? XLSX : MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    /**
     * Formatos de exportación disponibles en la API.
     *
     * @author DarwinG
     */
    public enum ExportFormat { XLSX, PDF }
}
