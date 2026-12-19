package pe.sotomayor.creditos.reports.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.reports.application.query.DashboardQuery;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListDashboardPaymentsServiceTest {

    @Mock
    private CurrentBranchProvider branches;
    @Mock
    private DashboardQuery query;

    /**
     * Conserva el desplazamiento largo y el alcance de la sucursal.
     */
    @Test
    void shouldPaginateWithinTheBranchUsingALongOffset() {

        /* Arrange */

        var service = new ListDashboardPaymentsService(new DashboardScope(branches, query), query);
        when(branches.getCurrentBranchId()).thenReturn(12L);
        when(query.payments(List.of(12L), 20, 42_949_672_940L))
                .thenReturn(List.of());
        when(query.countPayments(List.of(12L))).thenReturn(24L);

        /* Act */

        var result = service.list(Integer.MAX_VALUE, 20, null);

        /* Assert */

        assertThat(result.items()).isEmpty();
        assertThat(result.totalElements()).isEqualTo(24);
    }
}
