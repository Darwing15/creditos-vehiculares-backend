package pe.sotomayor.creditos.cash.application.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.sotomayor.creditos.cash.application.dto.request.RegisterCashTransactionRequest;
import pe.sotomayor.creditos.cash.application.usecase.RegisterCashCollectionUseCase;
import pe.sotomayor.creditos.cash.application.usecase.RegisterCashTransactionUseCase;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Integra el ingreso en Caja dentro de la misma transacción que aplica el pago.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class RegisterCashCollectionService implements RegisterCashCollectionUseCase {

    private final CashSessionRepository sessions;
    private final RegisterCashTransactionUseCase transactions;
    private final CurrentBranchProvider branches;

    @Override
    public void register(UUID paymentCode, BigDecimal amount, String description) {
        var session = sessions.findByBranchIdAndClosedAtIsNull(branches.getCurrentBranchId())
                .orElseThrow(() -> new ConflictException(ErrorCode.PAYMENT_CASH_SESSION_REQUIRED,
                        "Se requiere una caja abierta para recibir efectivo."));
        transactions.register(session.getId(), new RegisterCashTransactionRequest(
                paymentCode, CashTransactionKind.INCOME, amount, description));
    }
}
