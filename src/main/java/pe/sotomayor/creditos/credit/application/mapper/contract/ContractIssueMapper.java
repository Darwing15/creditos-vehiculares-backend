package pe.sotomayor.creditos.credit.application.mapper.contract;

import org.springframework.stereotype.Component;

import pe.sotomayor.creditos.credit.application.dto.contract.ContractPreparationResponse;
import pe.sotomayor.creditos.credit.domain.model.valueobject.ContractIssue;

/**
 * Publica auditabilidad y cronograma sin retornar el contenido binario.
 *
 * @author DarwinG
 */
@Component
public class ContractIssueMapper {

    /**
     * Convierte una revision almacenada en el resumen publico.
     */
    public ContractPreparationResponse.Issue toResponse(ContractIssue issue) {

        var schedule = issue.snapshot().schedule().stream().map(row ->
                new ContractPreparationResponse.Row(
                        row.number(),
                        row.dueDate(),
                        row.principal(),
                        row.interest(),
                        row.amount(),
                        row.outstandingPrincipal())).toList();

        var documents = issue.documents().stream().map(doc ->
                new ContractPreparationResponse.Document(
                        doc.type(),
                        doc.templateVersion(),
                        doc.pages(),
                        doc.issuedSha256(),
                        doc.signedOn(),
                        doc.archivedAt(),
                        doc.archivedBy())).toList();

        return new ContractPreparationResponse.Issue(
                issue.code(),
                issue.revision(),
                issue.debtDate(),
                issue.assignmentDate(),
                issue.firstDueDate(),
                issue.issuedAt(),
                issue.issuedBy(),
                issue.snapshot().supplemental(),
                schedule,
                documents
        );
    }
}
