package pe.sotomayor.creditos.reports.application.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pe.sotomayor.creditos.reports.application.dto.response.OperationalReportPage;
import pe.sotomayor.creditos.reports.application.model.OperationalReport;
import pe.sotomayor.creditos.reports.application.query.OperationalReportQuery;
import pe.sotomayor.creditos.reports.application.query.OperationalReportQuery.Filter;
import pe.sotomayor.creditos.reports.application.usecase.GetOperationalReportUseCase;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Aplica el alcance de la sesión y la fecha comercial a las lecturas de reportes.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class GetOperationalReportService implements GetOperationalReportUseCase {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final int EXPORT_LIMIT = 10_000;

    private final CurrentBranchProvider branches;
    private final OperationalReportQuery query;
    private final Clock clock;

    @Override
    public OperationalReportPage page(OperationalReport report, LocalDate from, LocalDate to, int page, int size) {
        var filter = filter(report, from, to);
        long total = query.count(report, filter);
        long offset = (long) page * size;
        var rows = offset < total ? query.list(report, filter, size, offset) : List.<List<Object>>of();
        return new OperationalReportPage(report.columns(), rows, total);
    }

    @Override
    public OperationalReportPage export(OperationalReport report, LocalDate from, LocalDate to) {
        var rows = query.list(report, filter(report, from, to), EXPORT_LIMIT + 1, 0);
        if (rows.size() > EXPORT_LIMIT) {
            throw new ValidationException(ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED,
                    "The report exceeds the maximum export size of " + EXPORT_LIMIT + " rows");
        }
        return new OperationalReportPage(report.columns(), rows, rows.size());
    }

    private Filter filter(OperationalReport report, LocalDate from, LocalDate to) {
        if (to.getYear() < 1 || to.isAfter(LocalDate.now(clock.withZone(LIMA)))) {
            throw new ValidationException(ErrorCode.VALIDATION_ERROR, "Invalid report end date");
        }
        if (report == OperationalReport.ARREARS) {
            if (from != null) {
                throw new ValidationException(ErrorCode.VALIDATION_ERROR, "Arrears requires only a cutoff date");
            }
            return new Filter(branches.getCurrentBranchId(), null,
                    to.plusDays(1).atStartOfDay(LIMA).toOffsetDateTime(), to);
        }
        if (from == null || from.getYear() < 1 || from.isAfter(to)) {
            throw new ValidationException(ErrorCode.VALIDATION_ERROR, "Invalid report start date");
        }
        return new Filter(branches.getCurrentBranchId(), from.atStartOfDay(LIMA).toOffsetDateTime(),
                to.plusDays(1).atStartOfDay(LIMA).toOffsetDateTime(), to);
    }
}
