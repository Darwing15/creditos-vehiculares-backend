package pe.sotomayor.creditos.credit.presentation.controller;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.SchedulePreviewResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.PreviewScheduleUseCase;

import java.util.UUID;

/**
 * Expone la distribucion preliminar de una solicitud sin formalizarla.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/credit-applications")
@RequiredArgsConstructor
public class SchedulePreviewController {
    private final PreviewScheduleUseCase service;

    /**
     * Consulta una propuesta usando las condiciones financieras registradas.
     *
     * @param applicationCode codigo publico de la solicitud aprobada
     * @return distribucion preliminar sin fechas
     */
    @GetMapping("/{applicationCode}/schedule-preview")
    public ResponseEntity<SchedulePreviewResponse> preview(@PathVariable UUID applicationCode) {
        return ResponseEntity.ok(service.preview(applicationCode));
    }
}
