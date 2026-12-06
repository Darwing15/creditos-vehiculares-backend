/*
 * V8: Cobranza contractual de cuotas y permisos de pagos.
 *
 * @author DarwinG
 */

CREATE TABLE payments (
    id              BIGSERIAL PRIMARY KEY,
    code            UUID NOT NULL UNIQUE,
    installment_id  BIGINT NOT NULL REFERENCES installments(id),
    request_id      UUID NOT NULL,
    amount          NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    balance_after   NUMERIC(12, 2) NOT NULL CHECK (balance_after >= 0),
    currency        VARCHAR(3) NOT NULL CHECK (currency IN ('PEN', 'USD')),
    method          VARCHAR(8) NOT NULL CHECK (method IN ('CASH', 'TRANSFER', 'YAPE')),
    reference       VARCHAR(100),
    paid_at         TIMESTAMPTZ NOT NULL,
    received_by     BIGINT NOT NULL REFERENCES users(id),
    created_by      BIGINT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by      BIGINT,
    updated_at      TIMESTAMPTZ,
    CONSTRAINT uk_payments_installment_request UNIQUE (installment_id, request_id),
    CONSTRAINT chk_payments_method_details CHECK (
        (method = 'CASH' AND currency = 'PEN' AND reference IS NULL)
        OR (
            (method = 'TRANSFER' OR (method = 'YAPE' AND currency = 'PEN'))
            AND reference IS NOT NULL
            AND btrim(reference) <> ''
        )
    )
);

CREATE INDEX idx_payments_paid_at ON payments (paid_at);

COMMENT ON TABLE payments IS
'Stores payments applied atomically to the contractual balance of an installment.';

COMMENT ON COLUMN payments.code IS
'Public payment identifier. For cash payments, it also identifies the associated cash movement by request ID.';

COMMENT ON COLUMN payments.balance_after IS
'Outstanding contractual balance of the installment immediately after the payment was applied.';

COMMENT ON COLUMN payments.paid_at IS
'Timestamp when the payment was received, recorded by the server.';
