ALTER TABLE invoices
    ADD COLUMN currency_code VARCHAR(3);

UPDATE invoices
SET currency_code = 'USD';

ALTER TABLE invoices
    ALTER COLUMN currency_code SET DEFAULT 'VND',
    ALTER COLUMN currency_code SET NOT NULL,
    ADD CONSTRAINT ck_invoices_currency_code
        CHECK (currency_code IN ('USD', 'VND'));
