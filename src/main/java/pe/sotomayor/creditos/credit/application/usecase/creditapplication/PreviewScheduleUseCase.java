package pe.sotomayor.creditos.credit.application.usecase.creditapplication;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.SchedulePreviewResponse;

import java.util.UUID;

/**
 * Define la consulta de una distribucion referencial para una solicitud aprobada.
 *
 * @author DarwinG
 */
public interface PreviewScheduleUseCase {
    /**
     * Calcula la distribucion estimada sin generar obligaciones ni cuotas contractuales.
     *
     * @param code codigo publico de la solicitud
     * @return propuesta financiera sin fechas
     */
    SchedulePreviewResponse preview(UUID code);
}
