package pe.sotomayor.creditos.cash.application.dto.response;

import java.util.List;

/**
 * Pagina del historial de movimientos de una sesion.
 *
 * @author DarwinG
 */
public record CashTransactionPageResponse(
        List<CashTransactionResponse> items,
        boolean hasNext) {
}
