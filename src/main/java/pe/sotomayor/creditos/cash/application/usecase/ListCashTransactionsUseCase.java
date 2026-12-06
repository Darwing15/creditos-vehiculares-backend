package pe.sotomayor.creditos.cash.application.usecase;

import pe.sotomayor.creditos.cash.application.dto.response.CashTransactionPageResponse;

/**
 * Consulta los movimientos de una sesion de la sucursal autenticada.
 *
 * @author DarwinG
 */
public interface ListCashTransactionsUseCase {
    CashTransactionPageResponse list(long sessionId, int page);
}
