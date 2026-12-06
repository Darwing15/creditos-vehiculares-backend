package pe.sotomayor.creditos.cash.application.usecase;

import pe.sotomayor.creditos.cash.application.dto.response.CashSessionResponse;

import java.util.List;

/**
 * Consulta las sesiones recientes de la sucursal autenticada.
 *
 * @author DarwinG
 */
public interface ListCashSessionsUseCase {
    List<CashSessionResponse> list();
}
