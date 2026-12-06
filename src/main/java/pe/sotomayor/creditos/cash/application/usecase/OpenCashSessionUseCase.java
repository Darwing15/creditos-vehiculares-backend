package pe.sotomayor.creditos.cash.application.usecase;

import pe.sotomayor.creditos.cash.application.dto.request.OpenCashSessionRequest;

/**
 * Abre caja en la sucursal autenticada.
 *
 * @author DarwinG
 */
public interface OpenCashSessionUseCase {
    void open(OpenCashSessionRequest request);
}
