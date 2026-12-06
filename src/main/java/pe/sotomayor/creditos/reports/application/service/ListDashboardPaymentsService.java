package pe.sotomayor.creditos.reports.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPaymentPage;
import pe.sotomayor.creditos.reports.application.query.DashboardQuery;
import pe.sotomayor.creditos.reports.application.usecase.ListDashboardPaymentsUseCase;

import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

/**
 * Pagina las cobranzas y cuenta sus filas en la misma instantanea.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ListDashboardPaymentsService implements ListDashboardPaymentsUseCase {

    private final CurrentBranchProvider branches;
    private final DashboardQuery query;

    @Override
    public DashboardPaymentPage list(int page, int size) {
        long branchId = branches.getCurrentBranchId();
        return new DashboardPaymentPage(
                query.payments(branchId, size, (long) page * size),
                query.countPayments(branchId)
        );
    }
}
