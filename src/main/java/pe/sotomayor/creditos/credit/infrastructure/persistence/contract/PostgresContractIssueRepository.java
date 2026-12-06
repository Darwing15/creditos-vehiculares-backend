package pe.sotomayor.creditos.credit.infrastructure.persistence.contract;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.domain.model.valueobject.ContractIssue;
import pe.sotomayor.creditos.credit.domain.repository.ContractIssueRepository;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Almacena las emisiones en PostgreSQL. Las escrituras se serializan por solicitud.
 *
 * @author DarwinG
 */
@Repository
@RequiredArgsConstructor
public class PostgresContractIssueRepository implements ContractIssueRepository {
    private static final String METADATA = """
            SELECT issue_code, revision, debt_date, assignment_date, first_due_date, issued_at, issued_by, snapshot
            FROM credit_contract_issues WHERE application_id = :applicationId
            """;

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    @Override
    public List<ContractIssue> list(long applicationId) {
        return jdbc.sql(METADATA + " ORDER BY revision DESC")
                .param("applicationId", applicationId)
                .query(this::map).list().stream()
                .map(this::withDocuments).toList();
    }

    @Override
    public Optional<UUID> findLatestCode(long applicationId) {
        return jdbc.sql("""
                        SELECT issue_code FROM credit_contract_issues WHERE application_id = :applicationId
                        ORDER BY revision DESC LIMIT 1
                        """)
                .param("applicationId", applicationId)
                .query(UUID.class).optional();
    }

    @Override
    public Optional<ContractIssue> find(long applicationId, UUID issueCode) {
        return jdbc.sql(METADATA + " AND issue_code = :issueCode")
                .param("applicationId", applicationId)
                .param("issueCode", issueCode)
                .query(this::map).optional().map(this::withDocuments);
    }

    @Override
    @Transactional
    public ContractIssue save(long applicationId,
                              UUID expectedIssueCode,
                              UUID issueCode,
                              LocalDate debtDate,
                              LocalDate assignmentDate,
                              LocalDate firstDueDate,
                              long actor,
                              ContractIssue.Snapshot snapshot,
                              List<ContractIssue.IssuedFile> files) {
        lockApprovedApplication(applicationId);
        requireLatest(applicationId, expectedIssueCode);
        boolean creditExists = jdbc.sql("SELECT EXISTS (SELECT 1 FROM credits WHERE credit_application_id = :id)")
                .param("id", applicationId).query(Boolean.class).single();
        if (creditExists) {
            throw new ConflictException(ErrorCode.CREDIT_APPLICATION_ALREADY_FORMALIZED, "Credit already formalized");
        }

        jdbc.sql("""
                        INSERT INTO credit_contract_issues (issue_code, application_id, revision,
                            debt_date, assignment_date, first_due_date, issued_by, snapshot)
                        SELECT :code, :applicationId, COALESCE(MAX(revision), 0) + 1,
                            :debtDate, :assignmentDate, :firstDueDate, :actor, CAST(:snapshot AS jsonb)
                        FROM credit_contract_issues WHERE application_id = :applicationId
                        """)
                .param("code", issueCode)
                .param("applicationId", applicationId)
                .param("debtDate", debtDate)
                .param("assignmentDate", assignmentDate)
                .param("firstDueDate", firstDueDate)
                .param("actor", actor)
                .param("snapshot", encode(snapshot))
                .update();

        for (var file : files) {
            jdbc.sql("""
                            INSERT INTO credit_contract_documents (issue_code, template_type, template_version,
                                issued_pdf, issued_pages, issued_sha256)
                            VALUES (:code, :type, :version, :pdf, :pages, encode(digest(:pdf, 'sha256'), 'hex'))
                            """)
                    .param("code", issueCode)
                    .param("type", file.type().name())
                    .param("version", file.templateVersion())
                    .param("pdf", file.pdf())
                    .param("pages", file.pages())
                    .update();
        }
        return find(applicationId, issueCode).orElseThrow(PostgresContractIssueRepository::notFound);
    }

    @Override
    @Transactional
    public ContractIssue archive(long applicationId,
                                 UUID issueCode,
                                 ContractTemplateType type,
                                 ContractIssue.SignedFile signed) {
        lockApprovedApplication(applicationId);
        requireLatest(applicationId, issueCode);

        int updated = jdbc.sql("""
                        UPDATE credit_contract_documents SET signed_pdf = :pdf,
                            signed_sha256 = encode(digest(:pdf, 'sha256'), 'hex'),
                            signed_on = :signedOn, archived_at = now(), archived_by = :actor
                        WHERE issue_code = :code AND template_type = :type AND signed_pdf IS NULL
                        """)
                .param("pdf", signed.pdf())
                .param("signedOn", signed.signedOn())
                .param("actor", signed.actor())
                .param("code", issueCode)
                .param("type", type.name())
                .update();
        if (updated == 0) {
            boolean sameFile = jdbc.sql("""
                            SELECT signed_sha256 = encode(digest(:pdf, 'sha256'), 'hex') AND signed_on = :signedOn
                            FROM credit_contract_documents WHERE issue_code = :code AND template_type = :type
                            """)
                    .param("pdf", signed.pdf())
                    .param("signedOn", signed.signedOn())
                    .param("code", issueCode)
                    .param("type", type.name())
                    .query(Boolean.class).optional()
                    .orElseThrow(PostgresContractIssueRepository::notFound);
            if (!sameFile) {
                throw new ConflictException(ErrorCode.CREDIT_CONTRACT_ALREADY_ARCHIVED,
                        "The contract already has an archived signed copy");
            }
        }
        return find(applicationId, issueCode).orElseThrow(PostgresContractIssueRepository::notFound);
    }

    @Override
    public Optional<byte[]> findFile(long applicationId,
                                     UUID issueCode,
                                     ContractTemplateType type,
                                     boolean signed) {
        return jdbc.sql("""
                        SELECT CASE WHEN :signed THEN d.signed_pdf ELSE d.issued_pdf END AS pdf
                        FROM credit_contract_documents d JOIN credit_contract_issues i USING (issue_code)
                        WHERE i.application_id = :applicationId AND i.issue_code = :code AND d.template_type = :type
                          AND (NOT :signed OR d.signed_pdf IS NOT NULL)
                        """)
                .param("applicationId", applicationId)
                .param("code", issueCode)
                .param("type", type.name())
                .param("signed", signed)
                .query((row, index) -> row.getBytes(1))
                .optional();
    }

    private ContractIssue withDocuments(ContractIssue issue) {
        var documents = jdbc.sql("""
                        SELECT template_type, template_version, issued_pages, issued_sha256,
                               signed_on, archived_at, archived_by
                        FROM credit_contract_documents WHERE issue_code = :code ORDER BY template_type
                        """)
                .param("code", issue.code())
                .query((row, index) -> new ContractIssue.Document(
                        ContractTemplateType.valueOf(row.getString("template_type")),
                        row.getInt("template_version"),
                        row.getInt("issued_pages"),
                        row.getString("issued_sha256"),
                        row.getObject("signed_on", LocalDate.class),
                        row.getObject("archived_at", OffsetDateTime.class),
                        row.getObject("archived_by", Long.class)))
                .list();
        return new ContractIssue(
                issue.code(),
                issue.revision(),
                issue.debtDate(),
                issue.assignmentDate(),
                issue.firstDueDate(),
                issue.issuedAt(),
                issue.issuedBy(),
                issue.snapshot(),
                documents
        );
    }

    private ContractIssue map(ResultSet row, int rowNumber) throws SQLException {
        return new ContractIssue(
                row.getObject("issue_code", UUID.class),
                row.getInt("revision"),
                row.getObject("debt_date", LocalDate.class),
                row.getObject("assignment_date", LocalDate.class),
                row.getObject("first_due_date", LocalDate.class),
                row.getObject("issued_at", OffsetDateTime.class),
                row.getLong("issued_by"), decode(row.getString("snapshot")),
                List.of()
        );
    }

    private void lockApprovedApplication(long applicationId) {
        jdbc.sql("""
                        SELECT id FROM credit_applications WHERE id = :id
                            AND status = 'APPROVED' AND deleted_at IS NULL FOR UPDATE
                        """)
                .param("id", applicationId)
                .query(Long.class)
                .optional()
                .orElseThrow(PostgresContractIssueRepository::notFound);
    }

    private void requireLatest(long applicationId, UUID expectedIssueCode) {
        if (!Objects.equals(findLatestCode(applicationId).orElse(null), expectedIssueCode)) {
            throw new ConflictException(ErrorCode.CONCURRENT_MODIFICATION, "The current contract issue changed");
        }
    }

    private String encode(ContractIssue.Snapshot snapshot) {
        try {
            return json.writeValueAsString(snapshot);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Could not serialize the contract snapshot", failure);
        }
    }

    private ContractIssue.Snapshot decode(String snapshot) {
        try {
            return json.readValue(snapshot, ContractIssue.Snapshot.class);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Could not read the contract snapshot", failure);
        }
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException(ErrorCode.RESOURCE_NOT_FOUND, "Contract document was not found");
    }
}
