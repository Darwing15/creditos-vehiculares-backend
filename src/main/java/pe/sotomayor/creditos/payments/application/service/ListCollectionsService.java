package pe.sotomayor.creditos.payments.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.payments.application.dto.request.CollectionBand;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionPage;
import pe.sotomayor.creditos.payments.application.query.CollectionQuery;
import pe.sotomayor.creditos.payments.application.usecase.ListCollectionsUseCase;

import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Calcula los limites de la fecha comercial con el reloj compartido.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ListCollectionsService implements ListCollectionsUseCase {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final CurrentBranchProvider branches;
    private final CollectionQuery query;
    private final Clock clock;

    @Override
    public CollectionPage list(
            String search,
            CollectionBand band,
            int page,
            int size) {

        var date = LocalDate.now(clock.withZone(LIMA));

        return query.find(
                branches.getCurrentBranchId(),
                date,
                date.atStartOfDay(LIMA).toOffsetDateTime(),
                date.plusDays(1).atStartOfDay(LIMA).toOffsetDateTime(),
                search.strip(),
                band,
                page,
                size
        );
    }
}
