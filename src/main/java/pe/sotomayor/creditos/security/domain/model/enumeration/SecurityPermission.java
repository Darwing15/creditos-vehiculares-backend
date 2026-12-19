package pe.sotomayor.creditos.security.domain.model.enumeration;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Define las autoridades estables admitidas por el modulo de seguridad.
 *
 * <p>
 * Un rol almacena estos codigos, independientemente de su nombre visible.
 * El catalogo permite validar solicitudes y calcular los permisos necesarios
 * para conservar un administrador capaz de gestionar todo el modulo.
 * </p>
 *
 * @author DarwinG
 */
public enum SecurityPermission {
    /**
     * Permite consultar los usuarios de la administracion central.
     */
    USERS_READ("security:users:read"),
    /**
     * Permite crear, editar o desactivar usuarios, sujeto a las reglas del servicio.
     */
    USERS_WRITE("security:users:write"),
    /**
     * Permite asignar un rol; se exige ademas de la escritura de usuarios.
     */
    USERS_ASSIGN_ROLE("security:users:assign-role"),
    /**
     * Permite consultar roles, sus permisos y el catalogo de autoridades.
     */
    ROLES_READ("security:roles:read"),
    /**
     * Permite gestionar metadatos y desactivacion de roles, sin conceder permisos.
     */
    ROLES_WRITE("security:roles:write"),
    /**
     * Permite sustituir los permisos de un rol dentro de los privilegios del actor.
     */
    ROLES_MANAGE_PERMISSIONS("security:roles:manage-permissions"),
    /**
     * Permite consultar las sucursales del modulo administrativo.
     */
    BRANCHES_READ("security:branches:read"),
    /**
     * Permite crear, editar y desactivar sucursales bajo las reglas de negocio.
     */
    BRANCHES_WRITE("security:branches:write"),

    CUSTOMERS_READ("customers:read"),

    /**
     * Crear y editar fichas de la sucursal.
     */
    CUSTOMERS_WRITE("customers:write"),

    VEHICLES_READ("vehicles:read"),

    /**
     * Crear y editar unidades disponibles de la sucursal.
     */
    VEHICLES_WRITE("vehicles:write"),

    /**
     * Consulta solicitudes de la sucursal autenticada.
     */
    CREDIT_APPLICATIONS_READ("credit-applications:read"),
    /**
     * Simula y registra solicitudes sin resolverlas.
     */
    CREDIT_APPLICATIONS_CREATE("credit-applications:create"),
    /**
     * Aprueba, rechaza o cancela solicitudes de su sucursal.
     */
    CREDIT_APPLICATIONS_RESOLVE("credit-applications:resolve"),

    CASH_READ("cash:read"),

    CASH_WRITE("cash:write"),

    /**
     * Permite consultar la cartera de la sucursal.
     */
    PAYMENTS_READ("payments:read"),

    /**
     * Permite registrar pagos de cuotas de la sucursal.
     */
    PAYMENTS_WRITE("payments:write"),

    /**
     * Consulta la configuracion global.
     */
    SETTINGS_READ("settings:read"),

    /**
     * Edita la configuracion global.
     */
    SETTINGS_WRITE("settings:write"),

    /**
     * Amplia unicamente las lecturas autorizadas del Dashboard a otras sedes.
     */
    DASHBOARD_ALL_BRANCHES("dashboard:all-branches");

    /**
     * Codigo persistido y comparado literalmente al evaluar una autorizacion.
     */
    private final String authority;

    /**
     * Asocia una constante Java con su codigo de autorizacion estable.
     *
     * @param authority codigo definido por el catalogo del modulo
     */
    SecurityPermission(String authority) {
        this.authority = authority;
    }

    /**
     * Obtiene el codigo utilizado en persistencia, respuestas y Spring Security.
     *
     * @return autoridad exacta de este permiso
     */
    public String authority() {
        return authority;
    }

    /**
     * Obtiene una coleccion inmutable con todas las autoridades admitidas.
     *
     * @return catalogo completo sin duplicados
     */
    public static Set<String> authorities() {
        return Arrays.stream(values())
                .map(SecurityPermission::authority)
                .collect(Collectors.toUnmodifiableSet());
    }
}
