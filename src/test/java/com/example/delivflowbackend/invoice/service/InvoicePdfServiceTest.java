package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.invoice.dto.InvoiceItemResponse;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentHistoryResponse;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentResponse;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentSummaryResponse;
import com.example.delivflowbackend.invoice.dto.InvoiceResponse;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentMethod;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InvoicePdfServiceTest {
    private final InvoicePdfService service = new InvoicePdfService();

    @Test
    void rendersInvoiceInformationAndFinancialSummary() throws Exception {
        InvoiceResponse invoice = invoice(List.of(
                item("Website design", "Landing page and responsive design", "1", "1250.00", "1250.00"),
                item("Content writing", "Homepage and product copy", "2", "125.50", "251.00")));
        InvoicePaymentHistoryResponse history = history(List.of(
                payment("2026-12-10", "500.00", "BANK_TRANSFER", "TX-100")));

        byte[] pdf = service.generate(invoice, history);

        assertThat(pdf).startsWith(new byte[]{0x25, 0x50, 0x44, 0x46});
        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(document.getNumberOfPages()).isEqualTo(1);
            assertThat(text)
                    .contains("INV-2026-000001")
                    .contains("Acme Studio")
                    .contains("Crème Client")
                    .contains("client@example.com")
                    .contains("Website Redesign")
                    .contains("Website design")
                    .contains("Landing page and responsive design")
                    .contains("1.501,00")
                    .contains("500,00")
                    .contains("1.001,00")
                    .contains("US$")
                    .contains("Partially Paid")
                    .contains("Issued")
                    .contains("SUMMARY")
                    .contains("Bank Transfer")
                    .contains("TX-100")
                    .contains("Page 1 of 1");
        }
    }

    @Test
    void handlesMissingOptionalInformation() throws Exception {
            InvoiceResponse invoice = new InvoiceResponse(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    "INV-2026-000002",
                    InvoiceStatus.ISSUED,
                    LocalDate.of(2026, 12, 13),
                    null,
                    null,
                    "Acme Studio",
                    "Website",
                    null,
                    null,
                    UUID.randomUUID(),
                    Instant.parse("2026-12-13T00:00:00Z"),
                    Instant.parse("2026-12-13T00:00:00Z"),
                    Instant.parse("2026-12-13T00:00:00Z"),
                    null,
                    null,
                    List.of(),
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    InvoicePaymentStatus.PAID,
                    "USD");

            byte[] pdf = service.generate(invoice, history(List.of()));

            try (PDDocument document = Loader.loadPDF(pdf)) {
                String text = new PDFTextStripper().getText(document);
                assertThat(text)
                        .contains("INV-2026-000002")
                        .contains("No invoice items.")
                        .contains("No payments recorded.")
                        .contains("0,00")
                        .contains("US$");
        }
    }

    @Test
    void rendersLongItemsAcrossMultiplePages() throws Exception {
        List<InvoiceItemResponse> items = new ArrayList<>();
        String longDescription = "Detailed scope ".repeat(120);
        for (int index = 0; index < 12; index++) {
            items.add(item("Item " + index, longDescription, "1", "10.00", "10.00"));
        }

        byte[] pdf = service.generate(invoice(items), history(List.of()));

        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(document.getNumberOfPages()).isGreaterThan(1);
            assertThat(text)
                    .contains("Detailed scope")
                    .contains("ITEM")
                    .contains("SUMMARY")
                    .contains("No payments recorded.")
                    .contains("Page 2 of");
        }
    }

    @Test
    void rendersVndAmountsUsingVietnameseCurrencyFormatting() throws Exception {
        InvoiceResponse invoice = invoice(List.of(
                item("Website design", "Landing page design", "1", "1250000", "1250000")),
                "VND");

        byte[] pdf = service.generate(invoice, history(List.of()));

        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("1.250.000").contains("₫");
        }
    }

    private InvoiceResponse invoice(List<InvoiceItemResponse> items) {
        return invoice(items, "USD");
    }

    private InvoiceResponse invoice(List<InvoiceItemResponse> items, String currencyCode) {
        return new InvoiceResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INV-2026-000001",
                InvoiceStatus.ISSUED,
                LocalDate.of(2026, 12, 13),
                LocalDate.of(2026, 12, 20),
                "December project invoice",
                "Acme Studio",
                "Website Redesign",
                "Crème Client",
                "client@example.com",
                UUID.randomUUID(),
                Instant.parse("2026-12-13T00:00:00Z"),
                Instant.parse("2026-12-13T00:00:00Z"),
                Instant.parse("2026-12-13T00:00:00Z"),
                null,
                null,
                items,
                new BigDecimal("1501.00"),
                new BigDecimal("1501.00"),
                new BigDecimal("500.00"),
                new BigDecimal("1001.00"),
                InvoicePaymentStatus.PARTIALLY_PAID,
                currencyCode);
    }

    private InvoiceItemResponse item(
            String name, String description, String quantity, String unitPrice, String lineTotal) {
        return new InvoiceItemResponse(
                UUID.randomUUID(),
                name,
                description,
                new BigDecimal(quantity),
                new BigDecimal(unitPrice),
                new BigDecimal(lineTotal),
                0,
                Instant.parse("2026-12-13T00:00:00Z"),
                Instant.parse("2026-12-13T00:00:00Z"));
    }

    private InvoicePaymentHistoryResponse history(List<InvoicePaymentResponse> payments) {
        return new InvoicePaymentHistoryResponse(
                new InvoicePaymentSummaryResponse(
                        new BigDecimal("500.00"),
                        new BigDecimal("1001.00"),
                        InvoicePaymentStatus.PARTIALLY_PAID),
                payments);
    }

    private InvoicePaymentResponse payment(
            String date, String amount, String method, String reference) {
        return new InvoicePaymentResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal(amount),
                LocalDate.parse(date),
                InvoicePaymentMethod.valueOf(method),
                reference,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    @Test
    void handlesUnsupportedUnicodeAndLongHeaderOrReferenceTextSafely() throws Exception {
        InvoiceResponse invoice = new InvoiceResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INV-2026-000099",
                InvoiceStatus.ISSUED,
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2027, 1, 20),
                "Dự án Thiết kế 🚀 — Launch milestone ✨",
                "Công ty Cổ phần Thiết kế Sáng tạo & Truyền thông Số Việt Nam 🚀",
                "Hệ thống Quản trị Giao nhận Sản phẩm Cho Khách hàng Doanh nghiệp Lớn",
                "Nguyễn Minh Đức — Giám đốc Sản phẩm Khu vực Đông Nam Á",
                "minh.duc.nguyen.enterprise.billing@very-long-client-domain.example.com",
                UUID.randomUUID(),
                Instant.parse("2026-12-20T00:00:00Z"),
                Instant.parse("2026-12-20T00:00:00Z"),
                Instant.parse("2026-12-20T00:00:00Z"),
                null,
                null,
                List.of(item("Thiết kế UI 🚀", "Giao diện tiếng Việt & kiểm thử ✨", "1", "250000000.00", "250000000.00")),
                new BigDecimal("250000000.00"),
                new BigDecimal("250000000.00"),
                new BigDecimal("100000000.00"),
                new BigDecimal("150000000.00"),
                InvoicePaymentStatus.PARTIALLY_PAID,
                "VND");
        String longReference = "VCB-FT26354981234567890-ENTERPRISE-RETAINER-PHASE-ONE-VIETCOMBANK-TRANSFER-REF-99999";
        InvoicePaymentHistoryResponse history = history(List.of(
                payment("2026-12-21", "100000000.00", "BANK_TRANSFER", longReference)));

        byte[] pdf = service.generate(invoice, history);

        assertThat(pdf).startsWith(new byte[]{0x25, 0x50, 0x44, 0x46});
        try (PDDocument document = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text)
                    .contains("INV-2026-000099")
                    .contains("Nguyễn Minh Đức")
                    .contains("Thiết kế UI")
                    .contains("VCB-FT26354981234567890");
        }
    }

}
