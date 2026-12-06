package pe.sotomayor.creditos.reports.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.reports.application.model.OperationalReport;
import pe.sotomayor.creditos.reports.application.query.OperationalReportQuery;
import pe.sotomayor.creditos.reports.application.query.OperationalReportQuery.Filter;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetOperationalReportServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-20T04:50:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 19);

    @Mock
    private CurrentBranchProvider branches;
    @Mock
    private OperationalReportQuery query;

    @Test
    void usesLimaBoundariesAndTheAuthenticatedBranchForAPage() {

        /* Arrange */

        var service = new GetOperationalReportService(branches, query, CLOCK);
        var report = OperationalReport.PLACEMENTS;
        var from = TODAY.withDayOfMonth(1);
        var filter = new Filter(7, OffsetDateTime.parse("2026-11-01T00:00:00-05:00"),
                OffsetDateTime.parse("2026-11-20T00:00:00-05:00"), TODAY);
        List<List<Object>> rows = List.of(List.of("2026-11-19", "Sucursal"));
        when(branches.getCurrentBranchId()).thenReturn(7L);
        when(query.count(report, filter)).thenReturn(21L);
        when(query.list(report, filter, 20, 20)).thenReturn(rows);

        /* Act */

        var page = service.page(report, from, TODAY, 1, 20);

        /* Assert */

        assertThat(page.columns()).isEqualTo(report.columns());
        assertThat(page.rows()).isEqualTo(rows);
        assertThat(page.totalElements()).isEqualTo(21);
    }

    @Test
    void rejectsFutureAndReversedRangesAndAStartDateForArrears() {

        /* Arrange */

        var service = new GetOperationalReportService(branches, query, CLOCK);

        /* Act */

        var future = catchThrowable(() -> service.page(OperationalReport.PLACEMENTS, TODAY, TODAY.plusDays(1), 0, 20));
        var reversed = catchThrowable(() -> service.page(OperationalReport.ADVISORS, TODAY, TODAY.minusDays(1), 0, 20));
        var missingStart = catchThrowable(() -> service.page(OperationalReport.ADVISORS, null, TODAY, 0, 20));
        var unexpectedStart = catchThrowable(() -> service.export(OperationalReport.ARREARS, TODAY, TODAY));

        /* Assert */

        assertThat(new Throwable[]{future, reversed, missingStart, unexpectedStart})
                .allSatisfy(failure -> assertThat(failure).isInstanceOfSatisfying(ValidationException.class,
                        validation -> assertThat(validation.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR)));
        verifyNoInteractions(branches, query);
    }

    @Test
    void rejectsOversizedDownloadsWithoutTruncatingThem() {

        /* Arrange */

        var service = new GetOperationalReportService(branches, query, CLOCK);
        var filter = new Filter(7, null, OffsetDateTime.parse("2026-11-20T00:00:00-05:00"), TODAY);
        when(branches.getCurrentBranchId()).thenReturn(7L);
        List<List<Object>> rows = Collections.nCopies(10_001, List.of("Sucursal"));
        when(query.list(OperationalReport.ARREARS, filter, 10_001, 0)).thenReturn(rows);

        /* Act */

        var failure = catchThrowable(() -> service.export(OperationalReport.ARREARS, null, TODAY));

        /* Assert */

        assertThat(failure)
                .isInstanceOfSatisfying(ValidationException.class,
                        validation -> assertThat(validation.getErrorCode()).isEqualTo(ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED));
    }
}
