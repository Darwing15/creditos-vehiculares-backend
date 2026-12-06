/*
 * Emisiones y archivos firmados de cada solicitud aprobada.
 *
 * @author DarwinG
 */
CREATE TABLE credit_contract_issues (
    issue_code      UUID PRIMARY KEY,
    application_id  BIGINT NOT NULL REFERENCES credit_applications(id),
    revision        INTEGER NOT NULL CHECK (revision > 0),
    debt_date       DATE NOT NULL,
    assignment_date DATE NOT NULL CHECK (assignment_date >= debt_date),
    first_due_date  DATE NOT NULL CHECK (first_due_date > debt_date),
    issued_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    issued_by       BIGINT NOT NULL REFERENCES users(id),
    snapshot        JSONB NOT NULL CHECK (jsonb_typeof(snapshot) = 'object'),
    UNIQUE (application_id, revision)
);

CREATE TABLE credit_contract_documents (
    issue_code       UUID NOT NULL REFERENCES credit_contract_issues(issue_code),
    template_type    VARCHAR(32) NOT NULL,
    template_version INTEGER NOT NULL,
    issued_pdf       BYTEA NOT NULL CHECK (octet_length(issued_pdf) BETWEEN 1 AND 10485760),
    issued_pages     INTEGER NOT NULL CHECK (issued_pages BETWEEN 1 AND 64),
    issued_sha256    VARCHAR(64) NOT NULL CHECK (issued_sha256 ~ '^[a-f0-9]{64}$'),
    signed_pdf       BYTEA CHECK (octet_length(signed_pdf) BETWEEN 1 AND 10485760),
    signed_sha256    VARCHAR(64) CHECK (signed_sha256 ~ '^[a-f0-9]{64}$'),
    signed_on        DATE,
    archived_at      TIMESTAMPTZ,
    archived_by      BIGINT REFERENCES users(id),
    PRIMARY KEY (issue_code, template_type),
    FOREIGN KEY (template_type, template_version) REFERENCES contract_template_versions(template_type, version),
    CHECK ((signed_pdf IS NULL) = (signed_on IS NULL)
       AND (signed_pdf IS NULL) = (signed_sha256 IS NULL)
       AND (signed_pdf IS NULL) = (archived_at IS NULL)
       AND (signed_pdf IS NULL) = (archived_by IS NULL))
);

COMMENT ON TABLE credit_contract_issues IS 'Versioned contract preparations per approved application.';
COMMENT ON COLUMN credit_contract_issues.issue_code IS 'Stable issue identifier printed on both PDFs.';
COMMENT ON COLUMN credit_contract_issues.application_id IS 'Source application and its security scope.';
COMMENT ON COLUMN credit_contract_issues.revision IS 'Consecutive issue number within the application.';
COMMENT ON COLUMN credit_contract_issues.debt_date IS 'Planned signing date printed on the debt agreement.';
COMMENT ON COLUMN credit_contract_issues.assignment_date IS 'Planned signing date printed on the assignment agreement.';
COMMENT ON COLUMN credit_contract_issues.first_due_date IS 'Agreed first due date printed in Annex A.';
COMMENT ON COLUMN credit_contract_issues.issued_at IS 'Instant the two PDFs were stored.';
COMMENT ON COLUMN credit_contract_issues.issued_by IS 'User who generated the documents.';
COMMENT ON COLUMN credit_contract_issues.snapshot IS 'Operation terms, source values, and dated installments printed in the documents.';

COMMENT ON TABLE credit_contract_documents IS 'Immutable issued PDF and append-only signed copy for each instrument.';
COMMENT ON COLUMN credit_contract_documents.issue_code IS 'Issue identifier to which this document belongs.';
COMMENT ON COLUMN credit_contract_documents.template_type IS 'Type of the contract instrument.';
COMMENT ON COLUMN credit_contract_documents.template_version IS 'Authoritative Word template version used.';
COMMENT ON COLUMN credit_contract_documents.issued_pdf IS 'Exact generated PDF artifact.';
COMMENT ON COLUMN credit_contract_documents.issued_pages IS 'Number of pages in the issued copy.';
COMMENT ON COLUMN credit_contract_documents.issued_sha256 IS 'Fingerprint of the issued PDF.';
COMMENT ON COLUMN credit_contract_documents.signed_pdf IS 'Operator-verified PDF copy of the signed instrument.';
COMMENT ON COLUMN credit_contract_documents.signed_sha256 IS 'Fingerprint of the signed PDF for idempotent retries.';
COMMENT ON COLUMN credit_contract_documents.signed_on IS 'Declared date the contract was signed.';
COMMENT ON COLUMN credit_contract_documents.archived_at IS 'Instant the signed copy was saved.';
COMMENT ON COLUMN credit_contract_documents.archived_by IS 'User who verified and archived the signed copy.';
