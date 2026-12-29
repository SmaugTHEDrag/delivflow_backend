CREATE TYPE invoice_payment_method AS ENUM ('BANK_TRANSFER', 'CASH', 'CARD', 'OTHER');

CREATE TABLE invoice_payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_id UUID NOT NULL REFERENCES invoices(id) ON DELETE RESTRICT,
    amount NUMERIC(19,2) NOT NULL,
    payment_date DATE NOT NULL,
    payment_method invoice_payment_method NOT NULL,
    reference_number VARCHAR(100),
    note TEXT,
    created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    reversed_at TIMESTAMPTZ,
    reversed_by_user_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    reversal_reason TEXT,
    CONSTRAINT ck_invoice_payments_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_invoice_payments_reversal
        CHECK (
            (reversed_at IS NULL AND reversed_by_user_id IS NULL AND reversal_reason IS NULL)
            OR
            (reversed_at IS NOT NULL AND reversed_by_user_id IS NOT NULL
                AND length(btrim(reversal_reason)) > 0)
        )
);

CREATE INDEX idx_invoice_payments_invoice_date
    ON invoice_payments (invoice_id, payment_date DESC, created_at DESC);
CREATE INDEX idx_invoice_payments_invoice_active
    ON invoice_payments (invoice_id)
    WHERE reversed_at IS NULL;
