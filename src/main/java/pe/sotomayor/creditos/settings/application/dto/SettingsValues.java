package pe.sotomayor.creditos.settings.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Contratos de entrada y salida de la configuracion.
 *
 * @author DarwinG
 */
public final class SettingsValues {
    private SettingsValues() {
    }

    /**
     * Datos fiscales y version de la edicion.
     *
     * @author DarwinG
     */
    public record Company(
            @NotBlank
            @Size(max = 180)
            String legalName,

            @NotBlank
            @Pattern(regexp = "[0-9]{11}")
            String taxId,

            @NotBlank
            @Size(max = 250)
            String fiscalAddress,

            @NotNull
            @Min(0) Long version) {
    }

    /**
     * Maximo de cuotas y version de la edicion.
     *
     * @author DarwinG
     */
    public record CreditLimits(
            @NotNull
            @Min(1)
            @Max(12)
            Integer maxInstallments,

            @NotNull
            @Min(0)
            Long version) {
    }

    /**
     * Terminos vigentes para la pantalla administrativa.
     *
     * @author DarwinG
     */
    public record CreditPolicy(
            int maxInstallments,
            long version,
            int interestFreeInstallments,
            BigDecimal dailyMoratoryRate,
            List<RateBand> rateBands) {
    }

    /**
     * Tramo compensatorio con tope exclusivo. El ultimo tramo es abierto.
     *
     * @author DarwinG
     */
    public record RateBand(
            BigDecimal upperExclusive,
            BigDecimal monthlyRate) {
    }

    /**
     * Estado local del envio de nuevas consultas externas.
     *
     * @author DarwinG
     */
    public record Integrations(boolean factilizaEnabled) {
    }
}
