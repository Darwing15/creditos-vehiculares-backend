package pe.sotomayor.creditos.cash.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.cash.application.dto.request.RegisterCashTransactionRequest;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.application.usecase.RegisterCashTransactionUseCase;

import pe.sotomayor.creditos.cash.domain.exception.CashSessionNotFoundException;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.repository.CashTransactionRepository;
import pe.sotomayor.creditos.cash.domain.service.CashBranchLock;

import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Registra el movimiento sobre el saldo confirmado bajo el bloqueo de sucursal.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RegisterCashTransactionService implements RegisterCashTransactionUseCase {

    private final CashSessionRepository sessions;
    private final CashTransactionRepository transactions;
    private final CurrentBranchProvider branches;
    private final CurrentUserProvider users;
    private final CashBranchLock branchLock;
    private final CashMapper mapper;
    private final Clock clock;

    @Override
    public void register(long sessionId, RegisterCashTransactionRequest request) {

        long branchId = branches.getCurrentBranchId();

        branchLock.lockActiveBranch(branchId);

        var session = sessions.findByIdAndBranchId(sessionId, branchId)
                .orElseThrow(CashSessionNotFoundException::new);

        var movement = mapper.toTransaction(
                request,
                sessionId,
                users.getCurrentUserId(),
                OffsetDateTime.now(clock)
        );

        var previous = transactions.findBySessionIdAndRequestId(
                sessionId, request.requestId());

        if (previous.isPresent()) {
            previous.get().verifyReplay(movement);
            return;
        }
        session.validateTransaction(movement, transactions.getTotals(sessionId));
        transactions.save(movement);
    }
}
