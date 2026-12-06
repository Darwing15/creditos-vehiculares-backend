package pe.sotomayor.creditos.cash.application.usecase;

import pe.sotomayor.creditos.cash.application.dto.request.CloseCashSessionRequest;

/**
 * Registra el arqueo y cierra la sesion.
 *
 * @author DarwinG
 */
public interface CloseCashSessionUseCase {
    void close(long sessionId, CloseCashSessionRequest request);
}
