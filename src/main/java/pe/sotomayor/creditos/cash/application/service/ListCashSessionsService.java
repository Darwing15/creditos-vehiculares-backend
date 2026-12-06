package pe.sotomayor.creditos.cash.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.cash.application.dto.response.CashSessionResponse;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.application.usecase.ListCashSessionsUseCase;

import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.cash.domain.model.valueobject.CashTotals;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.repository.CashTransactionRepository;

import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lee las sesiones y sus totales desde la misma instantanea de la base.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ListCashSessionsService implements ListCashSessionsUseCase {

    private final CashSessionRepository sessions;
    private final CashTransactionRepository transactions;
    private final CurrentBranchProvider branches;
    private final CashMapper mapper;

    @Override
    public List<CashSessionResponse> list() {

        var recent = sessions.findTop20ByBranchIdOrderByIdDesc(branches.getCurrentBranchId());

        if (recent.isEmpty()) {
            return List.of();
        }

        var sessionIds = recent.stream().map(CashSession::getId).toList();

        var totalsBySession = transactions.findTotalsBySessionIds(sessionIds).stream()
                .collect(Collectors.toMap(CashTotals::sessionId, Function.identity()));

        return recent.stream().map(session -> {
            var totals = totalsBySession.get(session.getId());
            return mapper.toSessionResponse(session, totals == null ? CashTotals.empty(session.getId()) : totals);
        }).toList();
    }
}
