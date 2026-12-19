package pe.sotomayor.creditos.reports.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardBranch;
import pe.sotomayor.creditos.reports.application.query.DashboardQuery;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import java.util.List;

/**
 * Resuelve el filtro del Dashboard sin modificar la sucursal operativa de la sesion.
 *
 * @author DarwinG
 */
@Component
@RequiredArgsConstructor
public class DashboardScope {
    private final CurrentBranchProvider current;
    private final DashboardQuery query;

    /**
     * Restringe toda seleccion explicita a lectores multisede. Las sedes inactivas
     * conservan su historico y las eliminadas se excluyen incluso del consolidado.
     *
     * @param branch identificador, ALL o null para la sede de la sesion
     * @return identificadores autorizados en la instantanea de la consulta
     */
    @PreAuthorize("#branch == null or hasAuthority('dashboard:all-branches')")
    public List<Long> resolve(String branch) {
        if (branch == null) {
            return List.of(current.getCurrentBranchId());
        }
        var ids = query.branches().stream()
                .map(DashboardBranch::id)
                .filter(id -> "ALL".equals(branch) || id.toString().equals(branch))
                .toList();
        if (ids.isEmpty()) {
            throw new ResourceNotFoundException(ErrorCode.BRANCH_NOT_FOUND, "Sede no disponible");
        }
        return ids;
    }
}
