package pe.sotomayor.creditos.settings.domain.repository;

import pe.sotomayor.creditos.settings.domain.model.ActiveContractTemplate;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateVersion;

import java.util.List;
import java.util.Optional;

/**
 * Persiste versiones inmutables de Word y la muestra PDF de cada version.
 *
 * @author DarwinG
 */
public interface ContractTemplateRepository {

    /** Consulta los dos Word activos en una misma lectura. */
    List<ActiveContractTemplate> findActive();

    /**
     * Consulta los metadatos en orden de version descendente.
     */
    List<ContractTemplateVersion> list(ContractTemplateType type);

    /**
     * Numera y guarda una version nueva con su muestra ya generada.
     */
    ContractTemplateVersion save(ContractTemplateType type, String fileName,
                                 byte[] docx, byte[] preview, long actor);

    /**
     * Devuelve los bytes de la muestra guardada para la version solicitada.
     */
    Optional<byte[]> findPreview(ContractTemplateType type, int version);

    /**
     * Activa una version si la activa actual coincide con la informada por el operador.
     */
    ContractTemplateVersion activate(ContractTemplateType type, int version,
                                     int expectedActiveVersion, long actor);
}
