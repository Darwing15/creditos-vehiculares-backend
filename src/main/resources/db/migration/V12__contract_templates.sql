/*
 * Catalogo global de plantillas por tipo de contrato.
 *
 * @author DarwinG
 */
CREATE TABLE contract_template_series (
    template_type    VARCHAR(32) PRIMARY KEY
        CHECK (template_type IN ('DEBT_RECOGNITION', 'VEHICLE_USE_ASSIGNMENT')),
    active_version   INTEGER
);

CREATE TABLE contract_template_versions (
    template_type    VARCHAR(32) NOT NULL REFERENCES contract_template_series(template_type),
    version          INTEGER NOT NULL CHECK (version > 0),
    file_name        VARCHAR(180) NOT NULL CHECK (btrim(file_name) <> ''),
    docx             BYTEA NOT NULL CHECK (octet_length(docx) BETWEEN 1 AND 1048576),
    preview_pdf      BYTEA NOT NULL CHECK (octet_length(preview_pdf) BETWEEN 1 AND 10485760),
    uploaded_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    uploaded_by      BIGINT NOT NULL REFERENCES users(id),
    activated_at     TIMESTAMPTZ,
    activated_by     BIGINT REFERENCES users(id),
    PRIMARY KEY (template_type, version),
    CHECK ((activated_at IS NULL) = (activated_by IS NULL))
);

ALTER TABLE contract_template_series ADD CONSTRAINT fk_contract_template_active
    FOREIGN KEY (template_type, active_version) REFERENCES contract_template_versions(template_type, version);

INSERT INTO contract_template_series (template_type)
VALUES ('DEBT_RECOGNITION'), ('VEHICLE_USE_ASSIGNMENT');

COMMENT ON TABLE contract_template_series IS 'Global contract template series and currently selected version.';
COMMENT ON COLUMN contract_template_series.template_type IS 'Stable code of the contract instrument.';
COMMENT ON COLUMN contract_template_series.active_version IS 'Current version for this type. NULL until selected.';

COMMENT ON TABLE contract_template_versions IS 'Versioned Word templates with their synthetic PDF previews.';
COMMENT ON COLUMN contract_template_versions.template_type IS 'Series to which this document belongs.';
COMMENT ON COLUMN contract_template_versions.version IS 'Sequential version within the document type.';
COMMENT ON COLUMN contract_template_versions.file_name IS 'Original Word file name for display.';
COMMENT ON COLUMN contract_template_versions.docx IS 'Validated original OOXML package.';
COMMENT ON COLUMN contract_template_versions.preview_pdf IS 'Sample PDF generated with fictitious operation data.';
COMMENT ON COLUMN contract_template_versions.uploaded_at IS 'Instant the version was saved.';
COMMENT ON COLUMN contract_template_versions.uploaded_by IS 'Authenticated uploader.';
COMMENT ON COLUMN contract_template_versions.activated_at IS 'Most recent instant this version was activated.';
COMMENT ON COLUMN contract_template_versions.activated_by IS 'User who last activated this version.';
