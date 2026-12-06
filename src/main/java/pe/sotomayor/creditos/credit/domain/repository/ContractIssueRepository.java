package pe.sotomayor.creditos.credit.domain.repository;

import pe.sotomayor.creditos.credit.domain.model.valueobject.ContractIssue;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persiste un expediente por solicitud y las dos piezas de cada revision.
 *
 * @author DarwinG
 */
public interface ContractIssueRepository {

    /**
     * Devuelve el historial desde la ultima revision.
     */
    List<ContractIssue> list(long applicationId);

    Optional<UUID> findLatestCode(long applicationId);

    Optional<ContractIssue> find(long applicationId, UUID issueCode);

    /**
     * Confirma ambos PDF como una revision nueva mientras el expediente conserva la revision esperada.
     */
    ContractIssue save(long applicationId, UUID expectedIssueCode, UUID issueCode,
                       LocalDate debtDate, LocalDate assignmentDate, LocalDate firstDueDate,
                       long actor, ContractIssue.Snapshot snapshot, List<ContractIssue.IssuedFile> files);

    /**
     * Archiva una copia firmada en la revision actual y admite el reintento de una carga identica.
     */
    ContractIssue archive(long applicationId, UUID issueCode, ContractTemplateType type, ContractIssue.SignedFile signed);

    Optional<byte[]> findFile(long applicationId, UUID issueCode, ContractTemplateType type, boolean signed);
}
