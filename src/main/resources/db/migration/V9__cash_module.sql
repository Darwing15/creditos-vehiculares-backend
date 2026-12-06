/*
 * V9: sesiones, movimientos y permisos de caja.
 *
 * @author DarwinG
 */

CREATE TABLE cash_sessions (
    id                  BIGSERIAL PRIMARY KEY,
    branch_id           BIGINT NOT NULL REFERENCES branches(id),
    opened_by           BIGINT NOT NULL REFERENCES users(id),
    opened_at           TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    opening_amount      NUMERIC(12, 2) NOT NULL CHECK (opening_amount >= 0),
    opening_request_id  UUID NOT NULL,
    closed_by           BIGINT REFERENCES users(id),
    closed_at           TIMESTAMPTZ,
    counted_amount      NUMERIC(12, 2) CHECK (counted_amount >= 0),
    closing_request_id  UUID,
    created_by          BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by          BIGINT,
    updated_at          TIMESTAMPTZ,
    deleted_at          TIMESTAMPTZ,
    is_deleted          BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (branch_id, opening_request_id),
    CHECK ((closed_by IS NULL AND closed_at IS NULL AND counted_amount IS NULL AND closing_request_id IS NULL)
       OR (closed_by IS NOT NULL AND closed_at IS NOT NULL AND counted_amount IS NOT NULL AND closing_request_id IS NOT NULL))
);

CREATE UNIQUE INDEX uk_cash_sessions_open_branch ON cash_sessions (branch_id) WHERE closed_at IS NULL;
CREATE INDEX idx_cash_sessions_branch_history ON cash_sessions (branch_id, id DESC);

CREATE TABLE cash_movements (
    id              BIGSERIAL PRIMARY KEY,
    session_id      BIGINT NOT NULL REFERENCES cash_sessions(id),
    request_id      UUID NOT NULL,
    recorded_by     BIGINT NOT NULL REFERENCES users(id),
    recorded_at     TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    kind            VARCHAR(7) NOT NULL CHECK (kind IN ('INCOME', 'EXPENSE')),
    amount          NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    description     VARCHAR(200) NOT NULL CHECK (btrim(description) <> ''),
    created_by      BIGINT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by      BIGINT,
    updated_at      TIMESTAMPTZ,
    deleted_at      TIMESTAMPTZ,
    is_deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (session_id, request_id)
);

CREATE INDEX idx_cash_movements_session_history ON cash_movements (session_id, id DESC);

COMMENT ON COLUMN cash_sessions.created_by IS
'Identifier of the user responsible for creating the cash session for auditing purposes.';

COMMENT ON COLUMN cash_sessions.created_at IS
'Timestamp when the cash session record was created in the system.';

COMMENT ON COLUMN cash_sessions.updated_by IS
'Identifier of the user responsible for the most recent update to the cash session for auditing purposes.';

COMMENT ON COLUMN cash_sessions.updated_at IS
'Timestamp when the cash session record was most recently updated.';

COMMENT ON COLUMN cash_sessions.deleted_at IS
'Timestamp when the cash session was logically deleted.';

COMMENT ON COLUMN cash_sessions.is_deleted IS
'Indicates whether the cash session has been logically deleted.';

COMMENT ON COLUMN cash_movements.created_by IS
'Identifier of the user responsible for creating the cash movement for auditing purposes.';

COMMENT ON COLUMN cash_movements.created_at IS
'Timestamp when the cash movement record was created in the system.';

COMMENT ON COLUMN cash_movements.updated_by IS
'Common auditing field for the user responsible for the most recent update. Cash movements are immutable.';

COMMENT ON COLUMN cash_movements.updated_at IS
'Common auditing field for the timestamp of the most recent update. Cash movements are immutable.';

COMMENT ON COLUMN cash_movements.deleted_at IS
'Timestamp when the cash movement was logically deleted.';

COMMENT ON COLUMN cash_movements.is_deleted IS
'Indicates whether the cash movement has been logically deleted.';
