package pe.sotomayor.creditos.settings.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Version activa observada al iniciar la eleccion. El valor cero indica que todavia no hay una.
 *
 * @author DarwinG
 */
public record ActivateContractTemplateRequest(@NotNull @PositiveOrZero Integer expectedActiveVersion) {
}
