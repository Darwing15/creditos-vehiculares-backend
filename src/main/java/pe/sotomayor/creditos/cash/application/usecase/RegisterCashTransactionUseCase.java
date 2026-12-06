package pe.sotomayor.creditos.cash.application.usecase;

import pe.sotomayor.creditos.cash.application.dto.request.RegisterCashTransactionRequest;

/**
 * Registra un movimiento manual de efectivo.
 *
 * @author DarwinG
 */
public interface RegisterCashTransactionUseCase {
    void register(long sessionId, RegisterCashTransactionRequest request);
}
