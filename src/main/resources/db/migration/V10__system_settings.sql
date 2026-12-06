/*
* V10: Configuracion global del sistema.
* Los valores fiscales proceden del contrato de referencia.
*
* @author DarwinG
*/

CREATE TABLE company_settings (
    singleton       SMALLINT PRIMARY KEY CHECK (singleton = 1),
    legal_name      VARCHAR(180) NOT NULL CHECK (btrim(legal_name) <> ''),
    tax_id          VARCHAR(11) NOT NULL CHECK (tax_id ~ '^[0-9]{11}$'),
    fiscal_address  VARCHAR(250) NOT NULL CHECK (btrim(fiscal_address) <> ''),
    version         BIGINT NOT NULL DEFAULT 0,
    updated_at      TIMESTAMPTZ,
    updated_by      BIGINT REFERENCES users(id)
);

COMMENT ON TABLE company_settings IS
'Global company fiscal identity administered in System Settings.';
COMMENT ON COLUMN company_settings.singleton IS
'Single row key. Only the value 1 is allowed.';
COMMENT ON COLUMN company_settings.legal_name IS
'Registered legal name of the company.';
COMMENT ON COLUMN company_settings.tax_id IS
'Peruvian RUC stored as exactly 11 digits.';
COMMENT ON COLUMN company_settings.fiscal_address IS
'Main fiscal address of the company.';
COMMENT ON COLUMN company_settings.version IS
'Incremented on each edit to detect stale updates. The seeded row starts at 0.';
COMMENT ON COLUMN company_settings.updated_at IS
'Instant of the latest saved edit. NULL for the seeded row.';
COMMENT ON COLUMN company_settings.updated_by IS
'Internal user identifier responsible for the latest saved edit. NULL for the seeded row.';

INSERT INTO company_settings (singleton, legal_name, tax_id, fiscal_address)
VALUES (1, 'INVERSIONES SOTOMAYOR E.I.R.L.', '20450213277', 'AV. RICARDO PALMA N.° 235, TOCACHE, SAN MARTÍN');

CREATE TABLE credit_policy_settings (
    singleton           SMALLINT PRIMARY KEY CHECK (singleton = 1),
    max_installments    SMALLINT NOT NULL CHECK (max_installments BETWEEN 1 AND 12),
    version             BIGINT NOT NULL DEFAULT 0,
    updated_at          TIMESTAMPTZ,
    updated_by          BIGINT REFERENCES users(id)
);

COMMENT ON TABLE credit_policy_settings IS
'Global credit application policy. Changes apply to new simulations and applications.';
COMMENT ON COLUMN credit_policy_settings.singleton IS
'Single row key. Only the value 1 is allowed.';
COMMENT ON COLUMN credit_policy_settings.max_installments IS
'Maximum number of monthly installments allowed for new simulations and applications.';
COMMENT ON COLUMN credit_policy_settings.version IS
'Incremented on each edit to detect stale updates. The seeded row starts at 0.';
COMMENT ON COLUMN credit_policy_settings.updated_at IS
'Instant of the latest saved edit. NULL for the seeded row.';
COMMENT ON COLUMN credit_policy_settings.updated_by IS
'Internal user identifier responsible for the latest saved edit. NULL for the seeded row.';

INSERT INTO credit_policy_settings (singleton, max_installments) VALUES (1, 12);
