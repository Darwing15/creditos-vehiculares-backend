package pe.sotomayor.creditos.reports.application.dto.response;

import pe.sotomayor.creditos.reports.application.model.OperationalReport.Column;

import java.util.List;

/**
 * Página de resultados en el orden del esquema de columnas.
 *
 * @author DarwinG
 */
public record OperationalReportPage(List<Column> columns, List<List<Object>> rows, long totalElements) {}
