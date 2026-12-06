package pe.sotomayor.creditos.credit.application.dto.creditapplication.response;

/**
 * Identidad visible de quien resolvio una solicitud de la sucursal consultada.
 *
 * @param resolvedBy identificador guardado al resolver; nulo si no hay responsable
 * @param name       nombre actual del usuario no eliminado, o nulo si no esta disponible
 * @author DarwinG
 */
public record CreditApplicationResolverResponse(Long resolvedBy, String name) {
}
