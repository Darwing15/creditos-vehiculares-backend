package pe.sotomayor.creditos.reports.application.model;

import java.util.List;

import static pe.sotomayor.creditos.reports.application.model.OperationalReport.CellType.*;

/**
 * Catálogo de reportes y esquema de columnas compartido entre consulta y exportación.
 *
 * @author DarwinG
 */
public enum OperationalReport {
    PLACEMENTS("Colocación de Créditos",
            new Column("Fecha de firma", DATE), new Column("Sucursal", TEXT),
            new Column("Crédito", TEXT), new Column("Cliente titular", TEXT),
            new Column("Vehículo", TEXT), new Column("Moneda", TEXT),
            new Column("Monto financiado", MONEY), new Column("Interés proyectado", MONEY)),
    ARREARS("Reporte de Mora y Carteras",
            new Column("Sucursal", TEXT), new Column("Crédito", TEXT),
            new Column("Cliente titular", TEXT), new Column("Tramo (días)", TEXT),
            new Column("Cuotas vencidas", INTEGER), new Column("Días de mora", INTEGER),
            new Column("Moneda", TEXT), new Column("Saldo vencido", MONEY)),
    ADVISORS("Eficiencia de Asesores",
            new Column("Sucursal", TEXT), new Column("Asesor", TEXT),
            new Column("Ingresadas", INTEGER), new Column("Aprobadas", INTEGER),
            new Column("Aprobación (%)", PERCENT));

    private final String title;
    private final List<Column> columns;

    OperationalReport(String title, Column... columns) {
        this.title = title;
        this.columns = List.of(columns);
    }

    public String title() {
        return title;
    }

    public List<Column> columns() {
        return columns;
    }

    /**
     * Formato de una celda sin cambiar el valor original.
     *
     * @author DarwinG
     */
    public enum CellType { TEXT, DATE, INTEGER, MONEY, PERCENT }

    /**
     * Etiqueta de la columna y tipo de sus valores.
     *
     * @author DarwinG
     */
    public record Column(String label, CellType type) {}
}
