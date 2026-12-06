package pe.sotomayor.creditos.cash.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.cash.application.dto.request.OpenCashSessionRequest;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.application.usecase.OpenCashSessionUseCase;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.service.CashBranchLock;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Crea una sola sesion abierta por sucursal y reconoce reintentos de apertura.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class OpenCashSessionService implements OpenCashSessionUseCase {

    private final CashSessionRepository sessions;
    private final CurrentBranchProvider branches;
    private final CurrentUserProvider users;
    private final CashBranchLock branchLock;
    private final CashMapper mapper;
    private final Clock clock;

    @Override
    public void open(OpenCashSessionRequest request) {

        long branchId = branches.getCurrentBranchId();

        branchLock.lockActiveBranch(branchId);

        long actorId = users.getCurrentUserId();

        var previous = sessions.findByBranchIdAndOpeningRequestId(
                branchId, request.requestId());

        if (previous.isPresent()) {
            previous.get().verifyOpeningReplay(actorId, request.amount());
            return;
        }
        if (sessions.existsByBranchIdAndClosedAtIsNull(branchId)) {
            throw new ConflictException(ErrorCode.CASH_SESSION_ALREADY_OPEN,
                    "La sucursal ya tiene una caja abierta.");
        }
        sessions.save(mapper.toSession(request, branchId, actorId, OffsetDateTime.now(clock)));
    }
}
