package pe.sotomayor.creditos.reports.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CollectionsOverview;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CreditOverview;
import pe.sotomayor.creditos.reports.application.query.DashboardQuery;

import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetDashboardServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), ZoneOffset.UTC);
    private static final LocalDate DATE = LocalDate.of(2026, 11, 30);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    @Mock
    private CurrentBranchProvider branches;
    @Mock
    private DashboardQuery query;

    @Test
    void shouldUseTheBranchAndCommercialDateWhenBothBlocksAreAuthorized() {

        /* Arrange */

        var service = new GetDashboardService(branches, query, CLOCK);
        var credit = new CreditOverview(2, 5, List.of());
        var collections = new CollectionsOverview(3, List.of(), List.of());
        when(branches.getCurrentBranchId()).thenReturn(12L);
        when(query.credits(12L, DATE, LIMA)).thenReturn(credit);
        when(query.collections(12L, DATE, LIMA)).thenReturn(collections);

        /* Act */

        var result = service.get(true, true);

        /* Assert */

        assertThat(result.date()).isEqualTo(DATE);
        assertThat(result.credit()).isEqualTo(credit);
        assertThat(result.collections()).isEqualTo(collections);
    }

    @Test
    void shouldSkipPaymentDataWhenOnlyCreditIsAuthorized() {

        /* Arrange */

        var service = new GetDashboardService(branches, query, CLOCK);
        var credit = new CreditOverview(2, 5, List.of());
        when(branches.getCurrentBranchId()).thenReturn(12L);
        when(query.credits(12L, DATE, LIMA)).thenReturn(credit);

        /* Act */

        var result = service.get(true, false);

        /* Assert */

        assertThat(result.credit()).isEqualTo(credit);
        assertThat(result.collections()).isNull();
        verify(query).credits(12L, DATE, LIMA);
        verifyNoMoreInteractions(query);
    }

    @Test
    void shouldSkipCreditDataWhenOnlyPaymentsAreAuthorized() {

        /* Arrange */

        var service = new GetDashboardService(branches, query, CLOCK);
        var collections = new CollectionsOverview(3, List.of(), List.of());
        when(branches.getCurrentBranchId()).thenReturn(12L);
        when(query.collections(12L, DATE, LIMA)).thenReturn(collections);

        /* Act */

        var result = service.get(false, true);

        /* Assert */

        assertThat(result.credit()).isNull();
        assertThat(result.collections()).isEqualTo(collections);
        verify(query).collections(12L, DATE, LIMA);
        verifyNoMoreInteractions(query);
    }
}
