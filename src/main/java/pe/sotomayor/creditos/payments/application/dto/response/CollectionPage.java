package pe.sotomayor.creditos.payments.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Cartera filtrada y paginada con indicadores generales de la sucursal.
 *
 * @author DarwinG
 */
public record CollectionPage(
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate date,
        List<CollectionItem> items,
        long totalElements,
        List<CollectionTotals> totals) {
}
