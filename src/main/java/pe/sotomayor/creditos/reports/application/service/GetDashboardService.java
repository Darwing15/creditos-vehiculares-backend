package pe.sotomayor.creditos.reports.application.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse;
import pe.sotomayor.creditos.reports.application.query.DashboardQuery;
import pe.sotomayor.creditos.reports.application.usecase.GetDashboardUseCase;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Lee los indicadores autorizados sobre una instantánea de la sucursal.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class GetDashboardService implements GetDashboardUseCase {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final CurrentBranchProvider branches;
    private final DashboardQuery query;
    private final Clock clock;

    @Override
    public DashboardResponse get(boolean canReadCredit, boolean canReadCollections) {
        var date = LocalDate.now(clock.withZone(LIMA));
        long branchId = branches.getCurrentBranchId();
        return new DashboardResponse(
                date,
                canReadCredit ? query.credits(branchId, date, LIMA) : null,
                canReadCollections ? query.collections(branchId, date, LIMA) : null
        );
    }
}
