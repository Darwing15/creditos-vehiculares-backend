package pe.sotomayor.creditos.credit.infrastructure.persistence.billing;

import java.util.Optional;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft.BuyerDocumentType;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft.Type;
import pe.sotomayor.creditos.credit.domain.repository.BillingDraftRepository;

/**
 * Almacena las revisiones y la auditoria del borrador en PostgreSQL.
 *
 * @author DarwinG
 */
@Repository
@RequiredArgsConstructor
public class PostgresBillingDraftRepository implements BillingDraftRepository {
    private final JdbcClient jdbc;

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<BillingDraft> findLatest(long creditId) {
        return jdbc.sql("""
                        SELECT document_type, buyer_document_type, buyer_document_number, buyer_name, version
                        FROM credit_billing_drafts
                        WHERE credit_id = :creditId
                        ORDER BY version DESC
                        LIMIT 1
                        """)
                .param("creditId", creditId)
                .query((row, index) -> new BillingDraft(
                        Type.valueOf(row.getString("document_type")),
                        BuyerDocumentType.valueOf(row.getString("buyer_document_type")),
                        row.getString("buyer_document_number"),
                        row.getString("buyer_name"),
                        row.getInt("version")))
                .optional();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean append(long creditId, BillingDraft draft, long actor) {
        return jdbc.sql("""
                        INSERT INTO credit_billing_drafts (credit_id, version, document_type, buyer_document_type,
                                                           buyer_document_number, buyer_name, saved_by)
                        VALUES (:creditId, :version, :type, :buyerType, :buyerNumber, :buyerName, :actor)
                        ON CONFLICT (credit_id, version) DO NOTHING
                        """)
                .param("creditId", creditId)
                .param("version", draft.version())
                .param("type", draft.type().name())
                .param("buyerType", draft.buyerDocumentType().name())
                .param("buyerNumber", draft.buyerDocumentNumber())
                .param("buyerName", draft.buyerName())
                .param("actor", actor)
                .update() == 1;
    }
}
