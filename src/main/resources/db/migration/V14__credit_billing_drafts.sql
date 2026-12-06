/*
 * Revisiones del borrador fiscal por credito formalizado.
 *
 * @author DarwinG
 */
CREATE TABLE credit_billing_drafts (
    credit_id             BIGINT NOT NULL REFERENCES credits(id),
    version               INTEGER NOT NULL CHECK (version > 0),
    document_type         VARCHAR(7) NOT NULL,
    buyer_document_type   VARCHAR(3) NOT NULL,
    buyer_document_number VARCHAR(20) NOT NULL CHECK (btrim(buyer_document_number) <> ''),
    buyer_name            VARCHAR(180) NOT NULL CHECK (btrim(buyer_name) <> ''),
    saved_by              BIGINT NOT NULL REFERENCES users(id),
    saved_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (credit_id, version),
    CONSTRAINT chk_credit_billing_draft_buyer CHECK (
        (document_type = 'FACTURA' AND buyer_document_type = 'RUC'
            AND buyer_document_number ~ '^[0-9]{11}$')
        OR (document_type = 'BOLETA' AND buyer_document_type IN ('DNI', 'CE'))
    )
);

COMMENT ON TABLE credit_billing_drafts IS 'Audited billing draft revisions.';
COMMENT ON COLUMN credit_billing_drafts.credit_id IS 'Formalized credit that determines the branch of the draft.';
COMMENT ON COLUMN credit_billing_drafts.version IS 'Sequential revision number within the credit.';
COMMENT ON COLUMN credit_billing_drafts.document_type IS 'Type of electronic document selected for the draft.';
COMMENT ON COLUMN credit_billing_drafts.buyer_document_type IS 'Type of buyer identification document.';
COMMENT ON COLUMN credit_billing_drafts.buyer_document_number IS 'Buyer identification number saved in the revision.';
COMMENT ON COLUMN credit_billing_drafts.buyer_name IS 'Buyer name or legal name saved in the revision.';
COMMENT ON COLUMN credit_billing_drafts.saved_by IS 'Authenticated operator who saved the revision.';
COMMENT ON COLUMN credit_billing_drafts.saved_at IS 'Timestamp recorded by the database when the revision was saved.';
