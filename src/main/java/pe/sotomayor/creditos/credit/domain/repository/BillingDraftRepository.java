package pe.sotomayor.creditos.credit.domain.repository;

import java.util.Optional;

import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft;

/**
 * Persiste el historial de revisiones del borrador fiscal de un credito.
 *
 * @author DarwinG
 */
public interface BillingDraftRepository {

    /**
     * Recupera la ultima revision del borrador asociado a un credito visible.
     *
     * @param creditId identificador interno del credito resuelto en su sucursal
     * @return ultima revision, si existe
     */
    Optional<BillingDraft> findLatest(long creditId);

    /**
     * Agrega una revision sin reemplazar una revision que ya se guardo.
     *
     * @param creditId identificador interno del credito
     * @param draft datos fiscales y numero de la nueva revision
     * @param actor identificador interno del operador
     * @return verdadero si se agrego la revision
     */
    boolean append(long creditId, BillingDraft draft, long actor);
}
