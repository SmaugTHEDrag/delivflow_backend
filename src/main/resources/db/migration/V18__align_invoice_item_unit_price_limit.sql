ALTER TABLE invoice_items
    DROP CONSTRAINT IF EXISTS ck_invoice_items_unit_price_limit,
    ADD CONSTRAINT ck_invoice_items_unit_price_limit CHECK (unit_price <= 9999999999999.99);
