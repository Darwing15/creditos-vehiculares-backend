package pe.sotomayor.creditos.cash.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.cash.application.dto.request.CloseCashSessionRequest;
import pe.sotomayor.creditos.cash.application.usecase.CloseCashSessionUseCase;

import pe.sotomayor.creditos.cash.domain.exception.CashSessionNotFoundException;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.repository.CashTransactionRepository;
import pe.sotomayor.creditos.cash.domain.service.CashBranchLock;

import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Cierra la sesion con el efectivo contado sobre el conjunto de movimientos revisado.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class CloseCashSessionService implements CloseCashSessionUseCase {

    private final CashSessionRepository sessions;
    private final CashTransactionRepository transactions;
    private final CurrentBranchProvider branches;
    private final CurrentUserProvider users;
    private final CashBranchLock branchLock;
    private final Clock clock;

    @Override
    public void close(long sessionId, CloseCashSessionRequest request) {

        long branchId = branches.getCurrentBranchId();

        branchLock.lockActiveBranch(branchId);

        var session = sessions.findByIdAndBranchId(sessionId, branchId)
                .orElseThrow(CashSessionNotFoundException::new);

        session.close(
                users.getCurrentUserId(),
                request.requestId(),
                request.amount(),
                request.movementCount(),
                transactions.getTotals(sessionId),
                OffsetDateTime.now(clock)
        );
    }
}
