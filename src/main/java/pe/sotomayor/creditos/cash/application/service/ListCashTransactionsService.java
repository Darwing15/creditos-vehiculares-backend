package pe.sotomayor.creditos.cash.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.cash.application.dto.response.CashTransactionPageResponse;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.application.usecase.ListCashTransactionsUseCase;

import pe.sotomayor.creditos.cash.domain.exception.CashSessionNotFoundException;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.repository.CashTransactionRepository;

import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

/**
 * Consulta movimientos despues de comprobar la pertenencia de la sesion.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ListCashTransactionsService implements ListCashTransactionsUseCase {

    private static final int PAGE_SIZE = 25;

    private final CashSessionRepository sessions;
    private final CashTransactionRepository transactions;
    private final CurrentBranchProvider branches;
    private final CashMapper mapper;

    @Override
    public CashTransactionPageResponse list(long sessionId, int page) {

        if (!sessions.existsByIdAndBranchId(sessionId, branches.getCurrentBranchId())) {
            throw new CashSessionNotFoundException();
        }

        var rows = transactions.findRecentBySessionId(sessionId, PAGE_SIZE + 1, (long) page * PAGE_SIZE);

        boolean hasNext = rows.size() > PAGE_SIZE;
        return mapper.toTransactionPage(hasNext ? rows.subList(0, PAGE_SIZE) : rows, hasNext);
    }
}
