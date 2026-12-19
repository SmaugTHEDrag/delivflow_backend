# Invoices and Payments

## Status

**Implemented:** invoice/payment source and unit tests exist. **Partial/blocked:** PostgreSQL lifecycle and full production evidence require the isolated test environment and/or business decisions.

## Invoice responsibilities

- Create and update draft invoices
- Add/update/remove items
- Issue and void invoices
- Download issued invoice PDFs
- List/get invoices

## Payment responsibilities

- Record payments
- List payment history
- Reverse payments
- Calculate paid/outstanding summaries

## Currency status

Current application/dashboard code includes VND handling and USD values can exist as invoice records. Flyway V13:

- Adds `currency_code`
- Sets existing rows to USD
- Sets the default for subsequent rows to VND

This migration must not be edited or assumed to represent a historical-conversion policy. Historical USD records must not be silently interpreted as VND. Currency conversion or reinterpretation requires explicit business approval.

## Important source references

- `src/main/java/com/example/delivflowbackend/invoice/controller/InvoiceController.java`
- `src/main/java/com/example/delivflowbackend/invoice/service/InvoiceService.java`
- `src/main/java/com/example/delivflowbackend/invoice/service/InvoicePaymentService.java`
- `src/main/java/com/example/delivflowbackend/invoice/service/InvoicePdfService.java`
- `src/main/java/com/example/delivflowbackend/invoice/entity/`
- `src/main/java/com/example/delivflowbackend/invoice/repository/`
- `src/main/resources/db/migration/V10__add_invoice_core.sql`
- `src/main/resources/db/migration/V11__add_invoice_items.sql`
- `src/main/resources/db/migration/V12__add_invoice_payments.sql`
- `src/main/resources/db/migration/V13__add_invoice_currency.sql`
- `src/test/java/com/example/delivflowbackend/invoice/`

## Known limitations

- Full PostgreSQL lifecycle, reversals, rollback and cross-workspace access require isolated runtime evidence.
- Phase 11 remains PARTIAL/BLOCKED.
