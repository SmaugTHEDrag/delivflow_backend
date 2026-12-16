ALTER TABLE invoices
    ADD COLUMN subtotal NUMERIC(19,2) NOT NULL DEFAULT 0,
    ADD COLUMN total NUMERIC(19,2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_invoices_subtotal_nonnegative CHECK (subtotal >= 0),
    ADD CONSTRAINT ck_invoices_total_matches_subtotal CHECK (total = subtotal);

CREATE TABLE invoice_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_id UUID NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    quantity NUMERIC(12,3) NOT NULL,
    unit_price NUMERIC(15,2) NOT NULL,
    line_total NUMERIC(19,2) NOT NULL,
    sort_order INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_invoice_items_name_nonempty CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_invoice_items_quantity_positive CHECK (quantity > 0),
    CONSTRAINT ck_invoice_items_quantity_limit CHECK (quantity <= 999999999.999),
    CONSTRAINT ck_invoice_items_unit_price_nonnegative CHECK (unit_price >= 0),
    CONSTRAINT ck_invoice_items_unit_price_limit CHECK (unit_price <= 99999999.99),
    CONSTRAINT ck_invoice_items_line_total_nonnegative CHECK (line_total >= 0),
    CONSTRAINT ck_invoice_items_line_total_consistent
        CHECK (line_total = round(quantity * unit_price, 2)),
    CONSTRAINT ck_invoice_items_sort_order CHECK (sort_order >= 0),
    CONSTRAINT uq_invoice_items_invoice_sort UNIQUE (invoice_id, sort_order)
);

CREATE INDEX idx_invoice_items_invoice_sort
    ON invoice_items (invoice_id, sort_order);

CREATE TRIGGER trg_invoice_items_updated_at
BEFORE UPDATE ON invoice_items
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE OR REPLACE FUNCTION enforce_invoice_item_mutability()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    invoice_status_value invoice_status;
BEGIN
    IF TG_OP = 'DELETE' THEN
        SELECT status INTO invoice_status_value FROM invoices WHERE id = OLD.invoice_id;
    ELSE
        SELECT status INTO invoice_status_value FROM invoices WHERE id = NEW.invoice_id;
    END IF;

    IF invoice_status_value IS DISTINCT FROM 'DRAFT' THEN
        RAISE EXCEPTION 'Invoice items are immutable unless the invoice is DRAFT';
    END IF;
    RETURN COALESCE(NEW, OLD);
END;
$$;

CREATE TRIGGER trg_invoice_items_mutability
BEFORE INSERT OR UPDATE OR DELETE ON invoice_items
FOR EACH ROW EXECUTE FUNCTION enforce_invoice_item_mutability();

CREATE OR REPLACE FUNCTION enforce_invoice_historical_delete()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF OLD.status IS DISTINCT FROM 'DRAFT' THEN
        RAISE EXCEPTION 'Issued and void invoices cannot be deleted';
    END IF;
    RETURN OLD;
END;
$$;

CREATE TRIGGER trg_invoices_historical_delete
BEFORE DELETE ON invoices
FOR EACH ROW EXECUTE FUNCTION enforce_invoice_historical_delete();
