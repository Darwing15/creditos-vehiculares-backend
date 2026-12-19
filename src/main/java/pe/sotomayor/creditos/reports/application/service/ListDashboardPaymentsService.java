package pe.sotomayor.creditos.reports.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPaymentPage;
import pe.sotomayor.creditos.reports.application.query.DashboardQuery;
import pe.sotomayor.creditos.reports.application.usecase.ListDashboardPaymentsUseCase;

import java.util.List;

/**
 * Pagina y cuenta las cobranzas de las sedes autorizadas en la misma instantanea.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ListDashboardPaymentsService implements ListDashboardPaymentsUseCase {

    private final DashboardScope scope;
    private final DashboardQuery query;

    /**
     * {@inheritDoc}
     */
    @Override
    public DashboardPaymentPage list(int page, int size, String branch) {
        List<Long> branchIds = scope.resolve(branch);
        return new DashboardPaymentPage(
                query.payments(branchIds, size, (long) page * size),
                query.countPayments(branchIds)
        );
    }
}
