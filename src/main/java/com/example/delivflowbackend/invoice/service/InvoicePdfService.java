package com.example.delivflowbackend.invoice.service;

import com.example.delivflowbackend.common.exception.PdfGenerationException;
import com.example.delivflowbackend.invoice.dto.InvoiceItemResponse;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentHistoryResponse;
import com.example.delivflowbackend.invoice.dto.InvoicePaymentResponse;
import com.example.delivflowbackend.invoice.dto.InvoiceResponse;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentMethod;
import com.example.delivflowbackend.invoice.entity.InvoicePaymentStatus;
import com.example.delivflowbackend.invoice.entity.InvoiceStatus;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;

@Service
public class InvoicePdfService {
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float MARGIN = 40;
    private static final float BOTTOM_MARGIN = 42;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2;
    private static final float LINE_HEIGHT = 13;
    private static final float TABLE_HEADER_HEIGHT = 24;
    private static final float TABLE_ROW_PADDING = 9;

    private static final Color PRIMARY_BLUE = new Color(0x25, 0x63, 0xEB);
    private static final Color NAVY = new Color(0x17, 0x20, 0x33);
    private static final Color SLATE = new Color(0x64, 0x74, 0x8B);
    private static final Color BORDER = new Color(0xD5, 0xDF, 0xEC);
    private static final Color BACKGROUND = new Color(0xF5, 0xF8, 0xFC);

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);

    private final byte[] regularFontBytes;
    private final byte[] boldFontBytes;
    private final byte[] logoBytes;

    public InvoicePdfService() {
        try {
            this.regularFontBytes = loadResourceBytes("/fonts/NotoSans-Regular.ttf");
            this.boldFontBytes = loadResourceBytes("/fonts/NotoSans-Bold.ttf");
            this.logoBytes = loadResourceBytes("/branding/logo_in_ui.png");
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to preload invoice PDF resources", exception);
        }
    }

    public byte[] generate(InvoiceResponse invoice, InvoicePaymentHistoryResponse paymentHistory) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PdfFonts fonts = loadFonts(document);
            PDImageXObject logo = loadLogo(document);
            PdfCanvas canvas = new PdfCanvas(document, fonts, logo);
            canvas.render(invoice, paymentHistory);
            canvas.addFooters();
            document.save(output);
            return output.toByteArray();
        } catch (IOException | RuntimeException exception) {
            throw new PdfGenerationException("Invoice PDF generation failed", exception);
        }
    }

    private PdfFonts loadFonts(PDDocument document) throws IOException {
        return new PdfFonts(
                PDType0Font.load(document, new ByteArrayInputStream(regularFontBytes)),
                PDType0Font.load(document, new ByteArrayInputStream(boldFontBytes)));
    }

    private PDImageXObject loadLogo(PDDocument document) throws IOException {
        return PDImageXObject.createFromByteArray(document, logoBytes, "DelivFlow logo");
    }

    private byte[] loadResourceBytes(String path) throws IOException {
        try (InputStream stream = getClass().getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing PDF resource: " + path);
            }
            return stream.readAllBytes();
        }
    }

    private record PdfFonts(PDFont regular, PDFont bold) {
    }

    private static final class PdfCanvas {
        private final PDDocument document;
        private final PdfFonts fonts;
        private final PDImageXObject logo;
        private PDPage page;
        private PDPageContentStream content;
        private float y;
        private int pageCount;
        private String invoiceNumber;

        private PdfCanvas(PDDocument document, PdfFonts fonts, PDImageXObject logo) {
            this.document = document;
            this.fonts = fonts;
            this.logo = logo;
        }

        private void render(InvoiceResponse invoice, InvoicePaymentHistoryResponse paymentHistory)
                throws IOException {
            invoiceNumber = invoice.invoiceNumber();
            startPage();
            renderHeader(invoice);
            renderClientAndProject(invoice);
            renderItems(invoice.items(), invoice.currencyCode());
            renderFinancialSummary(invoice);
            renderPaymentHistory(paymentHistory.payments(), invoice.currencyCode());
            closeContent();
        }

        private void startPage() throws IOException {
            page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            pageCount += 1;
            content = new PDPageContentStream(document, page);
            y = PAGE_HEIGHT - MARGIN;
            if (pageCount > 1) {
                drawText(MARGIN, y - 12, 10, fonts.bold, PRIMARY_BLUE,
                        "INVOICE " + value(invoiceNumber));
                drawLine(MARGIN, y - 22, PAGE_WIDTH - MARGIN, y - 22, BORDER, 1);
                y -= 38;
            }
        }

        private void renderHeader(InvoiceResponse invoice) throws IOException {
            float logoHeight = 34;
            float logoWidth = logo.getWidth() * logoHeight / logo.getHeight();
            float logoX = MARGIN;
            if (logoWidth > 145) {
                logoWidth = 145;
                logoHeight = logo.getHeight() * logoWidth / logo.getWidth();
            }
            content.drawImage(logo, logoX, y - logoHeight, logoWidth, logoHeight);

            drawText(PAGE_WIDTH - MARGIN, y - 12, 24, fonts.bold, NAVY, "INVOICE", true);
            drawText(PAGE_WIDTH - MARGIN, y - 31, 10, fonts.bold, PRIMARY_BLUE,
                    value(invoice.invoiceNumber()), true);
            drawStatusBadge(invoice.status());
            y -= 58;

            List<String> workspaceLines = wrapText(value(invoice.workspaceName()), fonts.bold, 13, CONTENT_WIDTH);
            drawLines(MARGIN, y, 13, fonts.bold, NAVY, workspaceLines);
            float workspaceHeight = Math.max(1, workspaceLines.size()) * 16;
            drawText(MARGIN, y - workspaceHeight - 2, 9, fonts.regular, SLATE, "Agency");
            y -= workspaceHeight + 26;

            drawMetadataRow("Issue date", date(invoice.issueDate()), "Due date", date(invoice.dueDate()));
            drawMetadataRow("Invoice status", invoiceStatus(invoice.status()), "Payment status",
                    paymentStatus(invoice.paymentStatus()));
            y -= 12;
        }

        private void renderClientAndProject(InvoiceResponse invoice) throws IOException {
            float columnWidth = CONTENT_WIDTH / 2 - 12;
            List<String> clientNameLines = wrapText(value(invoice.clientName()), fonts.bold, 11, columnWidth);
            List<String> clientEmailLines = hasText(invoice.clientEmail())
                    ? wrapText(invoice.clientEmail().trim(), fonts.regular, 9, columnWidth)
                    : List.of();
            List<String> projectNameLines = wrapText(value(invoice.projectName()), fonts.regular, 9, columnWidth);

            float leftHeight = clientNameLines.size() * 14 + clientEmailLines.size() * LINE_HEIGHT;
            float rightHeight = 14 + projectNameLines.size() * LINE_HEIGHT;
            float blockHeight = Math.max(42, Math.max(leftHeight, rightHeight)) + 18;
            ensureSpace(blockHeight + 30);

            drawSectionTitle("BILL TO");
            drawLines(MARGIN, y, 11, fonts.bold, NAVY, clientNameLines);
            if (!clientEmailLines.isEmpty()) {
                drawLines(MARGIN, y - clientNameLines.size() * 14 - 3, 9, fonts.regular, SLATE, clientEmailLines);
            }
            drawText(PAGE_WIDTH / 2, y, 11, fonts.bold, NAVY, "PROJECT");
            drawLines(PAGE_WIDTH / 2, y - 17, 9, fonts.regular, SLATE, projectNameLines);
            y -= blockHeight;
            if (hasText(invoice.description())) {
                drawWrappedText(MARGIN, y, 9, fonts.regular, SLATE,
                        invoice.description().trim(), CONTENT_WIDTH);
                y -= 12;
            }
        }

        private void renderItems(List<InvoiceItemResponse> items, String currencyCode) throws IOException {
            ensureSpace(92);
            drawSectionTitle("INVOICE ITEMS");
            drawItemsHeader();

            if (items == null || items.isEmpty()) {
                drawText(MARGIN + 8, y - 20, 9, fonts.regular, SLATE, "No invoice items.");
                y -= 34;
                return;
            }

            for (InvoiceItemResponse item : items) {
                renderItem(item, currencyCode);
            }
            y -= 14;
        }

        private void renderItem(InvoiceItemResponse item, String currencyCode) throws IOException {
            List<String> nameLines = wrapText(value(item.name()), fonts.regular, 8, 112);
            List<String> descriptionLines = wrapText(value(item.description()), fonts.regular, 8, 166);
            int maxLines = Math.max(1, Math.max(nameLines.size(), descriptionLines.size()));
            int linesPerPage = Math.max(1, (int) ((PAGE_HEIGHT - BOTTOM_MARGIN - MARGIN - 30) / LINE_HEIGHT));
            int fragments = Math.max(1, (int) Math.ceil((double) maxLines / linesPerPage));

            for (int fragment = 0; fragment < fragments; fragment++) {
                int start = fragment * linesPerPage;
                int end = Math.min(start + linesPerPage, maxLines);
                List<String> fragmentNames = slice(nameLines, start, end);
                List<String> fragmentDescriptions = slice(descriptionLines, start, end);
                float rowHeight = Math.max(32, (end - start) * LINE_HEIGHT + TABLE_ROW_PADDING);
                boolean startedNewPage = ensureTableRow(rowHeight);
                if (startedNewPage) {
                    drawItemsHeader();
                }
                drawItemRow(item, fragmentNames, fragmentDescriptions, rowHeight,
                        fragment == 0, currencyCode);
            }
        }

        private void renderFinancialSummary(InvoiceResponse invoice) throws IOException {
            ensureSpace(150);
            drawSectionTitle("SUMMARY");
            float labelX = PAGE_WIDTH - MARGIN - 210;
            float valueX = PAGE_WIDTH - MARGIN;
            drawSummaryLine(labelX, valueX, "Subtotal", money(invoice.subtotal(), invoice.currencyCode()));
            drawSummaryLine(labelX, valueX, "Total", money(invoice.total(), invoice.currencyCode()));
            drawSummaryLine(labelX, valueX, "Amount Paid", money(invoice.amountPaid(), invoice.currencyCode()));
            drawSummaryLine(labelX, valueX, "Outstanding Balance",
                    money(invoice.outstandingBalance(), invoice.currencyCode()), true);
            y -= 12;
        }

        private void renderPaymentHistory(List<InvoicePaymentResponse> payments, String currencyCode)
                throws IOException {
            ensureSpace(92);
            drawSectionTitle("PAYMENT HISTORY");
            if (payments == null || payments.isEmpty()) {
                drawText(MARGIN + 8, y - 20, 9, fonts.regular, SLATE, "No payments recorded.");
                y -= 34;
                return;
            }

            drawPaymentHeader();
            for (InvoicePaymentResponse payment : payments) {
                List<String> referenceLines = wrapText(value(payment.referenceNumber()), fonts.regular, 8, 125);
                float rowHeight = Math.max(30, referenceLines.size() * LINE_HEIGHT + TABLE_ROW_PADDING + 4);
                boolean startedNewPage = ensureTableRow(rowHeight);
                if (startedNewPage) {
                    drawPaymentHeader();
                }
                drawPaymentRow(payment, referenceLines, rowHeight, currencyCode);
            }
        }

        private void drawItemsHeader() throws IOException {
            ensureTableRow(TABLE_HEADER_HEIGHT);
            fillRect(MARGIN, y - TABLE_HEADER_HEIGHT, CONTENT_WIDTH, TABLE_HEADER_HEIGHT, BACKGROUND);
            drawRect(MARGIN, y - TABLE_HEADER_HEIGHT, CONTENT_WIDTH, TABLE_HEADER_HEIGHT, BORDER);
            float textY = y - 16;
            drawText(MARGIN + 8, textY, 8, fonts.bold, SLATE, "ITEM");
            drawText(MARGIN + 128, textY, 8, fonts.bold, SLATE, "DESCRIPTION");
            drawText(MARGIN + 306, textY, 8, fonts.bold, SLATE, "QTY");
            drawText(MARGIN + 366, textY, 8, fonts.bold, SLATE, "UNIT PRICE");
            drawText(PAGE_WIDTH - MARGIN - 8, textY, 8, fonts.bold, SLATE, "AMOUNT", true);
            y -= TABLE_HEADER_HEIGHT;
        }

        private void drawPaymentHeader() throws IOException {
            ensureTableRow(TABLE_HEADER_HEIGHT);
            fillRect(MARGIN, y - TABLE_HEADER_HEIGHT, CONTENT_WIDTH, TABLE_HEADER_HEIGHT, BACKGROUND);
            drawRect(MARGIN, y - TABLE_HEADER_HEIGHT, CONTENT_WIDTH, TABLE_HEADER_HEIGHT, BORDER);
            float textY = y - 16;
            drawText(MARGIN + 8, textY, 8, fonts.bold, SLATE, "DATE");
            drawText(MARGIN + 115, textY, 8, fonts.bold, SLATE, "METHOD");
            drawText(MARGIN + 278, textY, 8, fonts.bold, SLATE, "REFERENCE");
            drawText(PAGE_WIDTH - MARGIN - 8, textY, 8, fonts.bold, SLATE, "AMOUNT", true);
            y -= TABLE_HEADER_HEIGHT;
        }

        private void drawItemRow(InvoiceItemResponse item, List<String> names,
                                 List<String> descriptions, float rowHeight,
                                 boolean includeTotals, String currencyCode) throws IOException {
            drawRect(MARGIN, y - rowHeight, CONTENT_WIDTH, rowHeight, BORDER);
            float textY = y - 18;
            drawLines(MARGIN + 8, textY, 8, fonts.regular, NAVY, names);
            drawLines(MARGIN + 128, textY, 8, fonts.regular, NAVY, descriptions);
            if (includeTotals) {
                drawText(MARGIN + 306, textY, 8, fonts.regular, NAVY, quantity(item.quantity()));
                drawText(MARGIN + 366, textY, 8, fonts.regular, NAVY,
                        money(item.unitPrice(), currencyCode));
                drawText(PAGE_WIDTH - MARGIN - 8, textY, 8, fonts.bold, NAVY,
                        money(item.lineTotal(), currencyCode), true);
            }
            y -= rowHeight;
        }

        private void drawPaymentRow(
                InvoicePaymentResponse payment, List<String> referenceLines,
                float rowHeight, String currencyCode) throws IOException {
            drawRect(MARGIN, y - rowHeight, CONTENT_WIDTH, rowHeight, BORDER);
            float textY = y - 18;
            drawText(MARGIN + 8, textY, 8, fonts.regular, NAVY, date(payment.paymentDate()));
            drawText(MARGIN + 115, textY, 8, fonts.regular, NAVY,
                    paymentMethod(payment.paymentMethod()));
            drawLines(MARGIN + 278, textY, 8, fonts.regular, NAVY, referenceLines);
            drawText(PAGE_WIDTH - MARGIN - 8, textY, 8, fonts.bold, NAVY,
                    money(payment.amount(), currencyCode), true);
            y -= rowHeight;
        }

        private void drawSummaryLine(float labelX, float valueX, String label, String value)
                throws IOException {
            drawSummaryLine(labelX, valueX, label, value, false);
        }

        private void drawSummaryLine(float labelX, float valueX, String label, String value,
                                     boolean emphasized) throws IOException {
            float textY = y - 18;
            drawText(labelX, textY, emphasized ? 10 : 9,
                    emphasized ? fonts.bold : fonts.regular, emphasized ? NAVY : SLATE, label);
            drawText(valueX, textY, emphasized ? 11 : 9,
                    emphasized ? fonts.bold : fonts.regular, emphasized ? PRIMARY_BLUE : NAVY,
                    value, true);
            drawLine(labelX, y - 28, valueX, y - 28, BORDER, 0.5f);
            y -= 30;
        }

        private boolean ensureTableRow(float rowHeight) throws IOException {
            if (y - rowHeight < BOTTOM_MARGIN) {
                closeContent();
                startPage();
                return true;
            }
            return false;
        }

        private void ensureSpace(float requiredHeight) throws IOException {
            if (y - requiredHeight < BOTTOM_MARGIN) {
                closeContent();
                startPage();
            }
        }

        private void drawMetadataRow(String leftLabel, String leftValue,
                                     String rightLabel, String rightValue) throws IOException {
            drawText(MARGIN, y, 8, fonts.bold, SLATE, leftLabel.toUpperCase());
            drawText(PAGE_WIDTH / 2, y, 8, fonts.bold, SLATE, rightLabel.toUpperCase());
            drawText(MARGIN, y - 17, 10, fonts.regular, NAVY, leftValue);
            drawText(PAGE_WIDTH / 2, y - 17, 10, fonts.regular, NAVY, rightValue);
            y -= 36;
        }

        private void drawSectionTitle(String title) throws IOException {
            drawText(MARGIN, y, 9, fonts.bold, PRIMARY_BLUE, title);
            drawLine(MARGIN, y - 8, PAGE_WIDTH - MARGIN, y - 8, BORDER, 1);
            y -= 22;
        }

        private void drawStatusBadge(InvoiceStatus status) throws IOException {
            String label = invoiceStatus(status);
            float width = textWidth(label, fonts.bold, 8) + 18;
            float x = PAGE_WIDTH - MARGIN - width;
            float badgeY = y - 51;
            fillRect(x, badgeY, width, 18, status == InvoiceStatus.ISSUED
                    ? new Color(0xEF, 0xF6, 0xFF) : BACKGROUND);
            drawText(x + 9, badgeY + 5, 8, fonts.bold,
                    status == InvoiceStatus.ISSUED ? PRIMARY_BLUE : SLATE, label);
        }

        private void drawText(float x, float y, float size, PDFont font, Color color,
                              String text) throws IOException {
            drawText(x, y, size, font, color, text, false);
        }

        private void drawText(float x, float y, float size, PDFont font, Color color,
                              String text, boolean rightAligned) throws IOException {
            String safeText = sanitizeForFont(text, font);
            float textX = rightAligned ? x - textWidth(safeText, font, size) : x;
            content.beginText();
            content.setFont(font, size);
            content.setNonStrokingColor(color);
            content.newLineAtOffset(textX, y);
            content.showText(safeText);
            content.endText();
        }

        private void drawLines(float x, float y, float size, PDFont font, Color color,
                               List<String> lines) throws IOException {
            float lineY = y;
            for (String line : lines) {
                drawText(x, lineY, size, font, color, line);
                lineY -= LINE_HEIGHT;
            }
        }

        private void drawWrappedText(float x, float y, float size, PDFont font, Color color,
                                     String text, float width) throws IOException {
            List<String> lines = wrapText(text, font, size, width);
            drawLines(x, y, size, font, color, lines);
            this.y -= lines.size() * LINE_HEIGHT;
        }

        private void drawRect(float x, float y, float width, float height, Color color)
                throws IOException {
            content.setStrokingColor(color);
            content.setLineWidth(0.5f);
            content.addRect(x, y, width, height);
            content.stroke();
        }

        private void fillRect(float x, float y, float width, float height, Color color)
                throws IOException {
            content.setNonStrokingColor(color);
            content.addRect(x, y, width, height);
            content.fill();
        }

        private void drawLine(float startX, float startY, float endX, float endY,
                              Color color, float width) throws IOException {
            content.setStrokingColor(color);
            content.setLineWidth(width);
            content.moveTo(startX, startY);
            content.lineTo(endX, endY);
            content.stroke();
        }

        private void closeContent() throws IOException {
            if (content != null) {
                content.close();
                content = null;
            }
        }

        private void addFooters() throws IOException {
            int totalPages = document.getNumberOfPages();
            for (int index = 0; index < totalPages; index++) {
                PDPage footerPage = document.getPage(index);
                try (PDPageContentStream footer = new PDPageContentStream(
                        document, footerPage, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    footer.setStrokingColor(BORDER);
                    footer.setLineWidth(0.5f);
                    footer.moveTo(MARGIN, 30);
                    footer.lineTo(PAGE_WIDTH - MARGIN, 30);
                    footer.stroke();
                    footer.beginText();
                    footer.setFont(fonts.regular, 8);
                    footer.setNonStrokingColor(SLATE);
                    footer.newLineAtOffset(MARGIN, 17);
                    footer.showText("Generated by DelivFlow");
                    footer.endText();
                    String pageLabel = "Page " + (index + 1) + " of " + totalPages;
                    footer.beginText();
                    footer.setFont(fonts.regular, 8);
                    footer.setNonStrokingColor(SLATE);
                    footer.newLineAtOffset(PAGE_WIDTH - MARGIN - textWidth(pageLabel, fonts.regular, 8), 17);
                    footer.showText(pageLabel);
                    footer.endText();
                }
            }
        }

        private List<String> wrapText(String text, PDFont font, float size, float width)
                throws IOException {
            String normalized = sanitize(text).replaceAll("\\s+", " ").trim();
            if (normalized.isEmpty()) return List.of("");
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : normalized.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (textWidth(candidate, font, size) <= width) {
                    line.setLength(0);
                    line.append(candidate);
                    continue;
                }
                if (!line.isEmpty()) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (textWidth(word, font, size) <= width) {
                    line.append(word);
                    continue;
                }
                StringBuilder segment = new StringBuilder();
                for (char character : word.toCharArray()) {
                    String next = segment.toString() + character;
                    if (textWidth(next, font, size) > width && !segment.isEmpty()) {
                        lines.add(segment.toString());
                        segment.setLength(0);
                    }
                    segment.append(character);
                }
                line.append(segment);
            }
            if (!line.isEmpty()) lines.add(line.toString());
            return lines;
        }

        private List<String> slice(List<String> lines, int start, int end) {
            if (start >= lines.size()) return List.of("");
            return lines.subList(start, Math.min(end, lines.size()));
        }

        private float textWidth(String text, PDFont font, float size) throws IOException {
            return font.getStringWidth(sanitizeForFont(text, font)) / 1000 * size;
        }

        private String sanitizeForFont(String value, PDFont font) {
            String normalized = sanitize(value);
            if (normalized.isEmpty()) {
                return normalized;
            }
            StringBuilder safe = new StringBuilder(normalized.length());
            int index = 0;
            while (index < normalized.length()) {
                int codePoint = normalized.codePointAt(index);
                int charCount = Character.charCount(codePoint);
                if (codePoint >= 0x20 && codePoint <= 0x7E) {
                    safe.append((char) codePoint);
                } else {
                    String glyph = new String(Character.toChars(codePoint));
                    try {
                        font.encode(glyph);
                        safe.append(glyph);
                    } catch (IOException | IllegalArgumentException ex) {
                        safe.append('?');
                    }
                }
                index += charCount;
            }
            return safe.toString();
        }

        private String sanitize(String value) {
            if (value == null) return "";
            return value.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ')
                    .replace('\u0000', ' ');
        }

        private String value(String value) {
            return hasText(value) ? value.trim() : "—";
        }

        private boolean hasText(String value) {
            return value != null && !value.trim().isEmpty();
        }

        private String date(LocalDate date) {
            return date == null ? "—" : date.format(DATE_FORMAT);
        }

        private String money(BigDecimal amount, String currencyCode) {
            Currency currency = Currency.getInstance(currencyCode);
            NumberFormat format = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"));
            format.setCurrency(currency);
            int fractionDigits = currency.getDefaultFractionDigits();
            format.setMinimumFractionDigits(fractionDigits);
            format.setMaximumFractionDigits(Math.max(fractionDigits, 2));
            return format.format(amount == null ? BigDecimal.ZERO : amount.setScale(2, RoundingMode.HALF_UP));
        }

        private String quantity(BigDecimal quantity) {
            return quantity == null ? "—" : quantity.stripTrailingZeros().toPlainString();
        }

        private String invoiceStatus(InvoiceStatus status) {
            if (status == InvoiceStatus.ISSUED) return "Issued";
            if (status == InvoiceStatus.VOID) return "Cancelled";
            return "Draft";
        }

        private String paymentStatus(InvoicePaymentStatus status) {
            if (status == InvoicePaymentStatus.PARTIALLY_PAID) return "Partially Paid";
            if (status == InvoicePaymentStatus.PAID) return "Paid";
            return "Unpaid";
        }

        private String paymentMethod(InvoicePaymentMethod method) {
            if (method == null) return "—";
            String[] words = method.name().toLowerCase(Locale.ENGLISH).split("_");
            StringBuilder label = new StringBuilder();
            for (String word : words) {
                if (!label.isEmpty()) label.append(' ');
                label.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
            return label.toString();
        }
    }
}
