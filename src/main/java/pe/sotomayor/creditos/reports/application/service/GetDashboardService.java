package pe.sotomayor.creditos.reports.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardBranch;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse;
import pe.sotomayor.creditos.reports.application.query.DashboardQuery;
import pe.sotomayor.creditos.reports.application.usecase.GetDashboardUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Lee los indicadores autorizados sobre una instantanea de las sedes seleccionadas.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class GetDashboardService implements GetDashboardUseCase {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final DashboardScope scope;
    private final DashboardQuery query;
    private final Clock clock;

    /**
     * {@inheritDoc}
     */
    @Override
    public DashboardResponse get(boolean canReadCredit, boolean canReadCollections, String branch) {
        var date = LocalDate.now(clock.withZone(LIMA));
        List<Long> branchIds = scope.resolve(branch);
        return new DashboardResponse(
                date,
                canReadCredit ? query.credits(branchIds, date, LIMA) : null,
                canReadCollections ? query.collections(branchIds, date, LIMA) : null
        );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DashboardBranch> branches() {
        return query.branches();
    }
}
