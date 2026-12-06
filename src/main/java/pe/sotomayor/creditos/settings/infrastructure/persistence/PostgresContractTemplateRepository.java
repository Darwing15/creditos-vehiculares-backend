package pe.sotomayor.creditos.settings.infrastructure.persistence;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.settings.domain.model.ActiveContractTemplate;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateVersion;
import pe.sotomayor.creditos.settings.domain.repository.ContractTemplateRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Usa la fila de cada serie para serializar la numeracion y la activacion de versiones.
 *
 * @author DarwinG
 */
@Repository
@RequiredArgsConstructor
public class PostgresContractTemplateRepository implements ContractTemplateRepository {

    private static final String METADATA = """
            SELECT v.template_type, v.version, v.file_name, v.uploaded_at, v.uploaded_by,
                   v.activated_at, v.activated_by, v.version = s.active_version AS active
            FROM contract_template_versions v
            JOIN contract_template_series s ON s.template_type = v.template_type
            WHERE v.template_type = :type
            """;

    private final JdbcClient jdbc;

    @Override
    public List<ActiveContractTemplate> findActive() {
        return jdbc.sql("""
                        SELECT v.template_type, v.version, v.docx
                        FROM contract_template_series s
                        JOIN contract_template_versions v
                          ON v.template_type = s.template_type AND v.version = s.active_version
                        """)
                .query((row, index) -> new ActiveContractTemplate(
                        ContractTemplateType.valueOf(row.getString(1)), row.getInt(2), row.getBytes(3)))
                .list();
    }

    @Override
    public List<ContractTemplateVersion> list(ContractTemplateType type) {
        return jdbc.sql(METADATA + " ORDER BY v.version DESC")
                .param("type", type.name()).query(PostgresContractTemplateRepository::map).list();
    }

    @Override
    @Transactional
    public ContractTemplateVersion save(
            ContractTemplateType type,
            String fileName,
            byte[] docx,
            byte[] preview,
            long actor) {
        lockSeries(type);
        int version = jdbc.sql("""
                        INSERT INTO contract_template_versions
                            (template_type, version, file_name, docx, preview_pdf, uploaded_by)
                        SELECT :type, COALESCE(MAX(version), 0) + 1, :fileName, :docx, :preview, :actor
                        FROM contract_template_versions WHERE template_type = :type
                        RETURNING version
                        """)
                .param("type", type.name())
                .param("fileName", fileName)
                .param("docx", docx)
                .param("preview", preview)
                .param("actor", actor)
                .query(Integer.class).single();
        return get(type, version);
    }

    @Override
    public Optional<byte[]> findPreview(
            ContractTemplateType type,
            int version) {
        return jdbc.sql("""
                        SELECT preview_pdf FROM contract_template_versions
                        WHERE template_type = :type AND version = :version
                        """)
                .param("type", type.name())
                .param("version", version)
                .query((rs, row) -> rs.getBytes(1))
                .optional();
    }

    @Override
    @Transactional
    public ContractTemplateVersion activate(
            ContractTemplateType type,
            int version,
            int expectedActiveVersion,
            long actor) {

        int current = lockSeries(type);
        var target = get(type, version);
        if (current == version) {
            return target;
        }
        if (current != expectedActiveVersion) {
            throw new ConflictException(ErrorCode.CONCURRENT_MODIFICATION, "Active contract template changed");
        }
        jdbc.sql("""
                        UPDATE contract_template_versions SET activated_at = now(), activated_by = :actor
                        WHERE template_type = :type AND version = :version
                        """)
                .param("type", type.name())
                .param("version", version)
                .param("actor", actor)
                .update();
        jdbc.sql("""
                        UPDATE contract_template_series SET active_version = :version WHERE template_type = :type
                        """)
                .param("type", type.name())
                .param("version", version)
                .update();
        return get(type, version);
    }

    private int lockSeries(ContractTemplateType type) {
        return jdbc.sql("""
                        SELECT COALESCE(active_version, 0) FROM contract_template_series
                        WHERE template_type = :type FOR UPDATE
                        """)
                .param("type", type.name())
                .query(Integer.class).single();
    }

    private ContractTemplateVersion get(ContractTemplateType type, int version) {
        return jdbc.sql(METADATA + " AND v.version = :version")
                .param("type", type.name())
                .param("version", version)
                .query(PostgresContractTemplateRepository::map)
                .optional()
                .orElseThrow(() -> new ResourceNotFoundException(
                        ErrorCode.RESOURCE_NOT_FOUND, "Contract template version not found"));
    }

    private static ContractTemplateVersion map(ResultSet rs, int row) throws SQLException {
        return new ContractTemplateVersion(
                ContractTemplateType.valueOf(rs.getString("template_type")), rs.getInt("version"),
                rs.getString("file_name"), rs.getBoolean("active"),
                rs.getObject("uploaded_at", OffsetDateTime.class), rs.getLong("uploaded_by"),
                rs.getObject("activated_at", OffsetDateTime.class), rs.getObject("activated_by", Long.class));
    }
}
