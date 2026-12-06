package pe.sotomayor.creditos.payments.application.dto.request;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Tramos de dias de atraso mostrados en cobranza.
 *
 * @author DarwinG
 */
@Getter
@RequiredArgsConstructor
public enum CollectionBand {
    ALL(0, Integer.MAX_VALUE),
    DUE_TODAY(0, 0),
    LIGHT(1, 8),
    MEDIUM(9, 30),
    HIGH(31, Integer.MAX_VALUE);

    private final int minimumDays;
    private final int maximumDays;
}
