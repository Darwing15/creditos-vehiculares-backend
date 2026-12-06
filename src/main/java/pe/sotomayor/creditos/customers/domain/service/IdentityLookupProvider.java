package pe.sotomayor.creditos.customers.domain.service;

import pe.sotomayor.creditos.customers.domain.model.valueobject.IdentityData;

/**
 * Puerto de consulta externa, independiente del contrato HTTP del proveedor.
 *
 * @author DarwinG
 */
public interface IdentityLookupProvider {
    /**
     * @return datos minimos de un DNI ASCII de ocho digitos.
     */
    IdentityData lookup(String documentNumber);

    /**
     * Consulta el nombre o razon social asociado a un RUC.
     *
     * @param ruc numero de RUC de once digitos ASCII
     * @return nombre o razon social solo si la respuesta coincide con el RUC solicitado
     */
    String lookupRuc(String ruc);
}
