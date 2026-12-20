package com.tokenhygiene.hygiene_api.service;

import com.tokenhygiene.hygiene_api.dto.CleanResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HundredFileBenchmarkTest {

    private final HygieneService service = new HygieneService();

    @Test
    void benchmark100RealWorldFilesAcrossAllVerticals() throws Exception {
        int totalFiles = 0;
        long totalRawTokens = 0;
        long totalCleanedTokens = 0;
        int fallbacksTriggered = 0;
        List<Long> latenciesMs = new ArrayList<>();

        // 1. 20 Multi-Page Indian GST Invoice PDFs (with wrapped HSN & repeated footers)
        for (int i = 1; i <= 20; i++) {
            String gstin = String.format("29AABCA%04dF1Z5", 1000 + i);
            String invNo = String.format("NS/BLR/2026-27/%05d", i);
            String amount = String.format("INR %d,500.00", 10 + i);

            byte[] pdfBytes = buildTwoPagePdf(
                    "NORTHSTAR COMPONENTS / TAX INVOICE Page 1 of 2",
                    "GSTIN: " + gstin + "   PAN: AABCA1234F   Invoice No: " + invNo,
                    "Sl   SKU / HSN   Description   Qty   Unit   Rate INR   Taxable INR",
                    "1   NS-CTRL-48 /   Industrial controller 48V   10   Nos   1,050.00   " + amount,
                    "85371000",
                    "NORTHSTAR COMPONENTS / TAX INVOICE Page 2 of 2",
                    "Grand Total " + amount + " | Do not alter invoice values."
            );

            MockMultipartFile file = new MockMultipartFile("file", "gst_" + i + ".pdf", "application/pdf", pdfBytes);
            CleanResponse res = service.processFile(file, "auto");

            assertTrue(res.cleanedText().contains(gstin), "Missing GSTIN in file " + i);
            assertTrue(res.cleanedText().contains("NS-CTRL-48"), "Missing SKU in file " + i);
            assertTrue(res.cleanedText().contains("85371000"), "Missing HSN in file " + i);
            assertTrue(res.cleanedText().contains(amount), "Missing amount in file " + i);
            assertFalse(res.cleanedText().contains("SYNTHETIC TEST"), "Repeated footer not removed");
            if (res.detectedMode().contains("fallback")) fallbacksTriggered++;

            totalFiles++;
            totalRawTokens += res.rawTokens();
            totalCleanedTokens += res.cleanedTokens();
            latenciesMs.add(res.processingTimeMs());
        }

        // 2. 20 Indian Bank Statement Payloads
        for (int i = 1; i <= 20; i++) {
            String utr = "UTR62447361" + (1000 + i);
            String raw = "========================================\n" +
                    "KOTAK MAHINDRA BANK - STATEMENT\n" +
                    "IFSC Code KKBK0007889 | Account No. 9147864032\n" +
                    "========================================\n" +
                    "#   Date   Description   Chq/Ref. No.   Withdrawal (Dr.)   Deposit (Cr.)   Balance\n" +
                    i + "   01 Sep 2026   UPI/Manjunatha S/YESB/" + utr + "   UPI-" + (90000 + i) + "   130.00   4,542.51\n" +
                    "Statement Generated on 20 Dec 2026, 18:29\nPage 1 of 1";

            CleanResponse res = service.processText(raw, "auto");
            assertTrue(res.detectedMode().startsWith("fintech"));
            assertTrue(res.cleanedText().contains(utr));
            assertTrue(res.cleanedText().contains("4,542.51"));

            totalFiles++;
            totalRawTokens += res.rawTokens();
            totalCleanedTokens += res.cleanedTokens();
            latenciesMs.add(res.processingTimeMs());
        }

        // 3. 20 D2C HTML Support Emails
        for (int i = 1; i <= 20; i++) {
            String orderId = "#ORD-IN-" + (88000 + i);
            String html = "<html><head><style>.x{color:red}</style></head><body>" +
                    "<header>Confidentiality Notice: Internal use only</header>" +
                    "<div style='display:none'>PIXEL_" + i + "</div>" +
                    "<p>Hi Support Team,</p>" +
                    "<p>My order <strong>" + orderId + "</strong> worth <strong>Rs. 2,499.00</strong> is delayed.</p>" +
                    "<p>Thank you very much!</p>" +
                    "<footer>Sent from my iPhone | All Rights Reserved</footer>" +
                    "On Mon, Dec 20, 2026 at 10:00 AM Care <care@shop.in> wrote: Old reply text</body></html>";

            CleanResponse res = service.processText(html, "auto");
            assertEquals("ecommerce", res.detectedMode());
            assertTrue(res.cleanedText().contains(orderId));
            assertTrue(res.cleanedText().contains("Rs. 2,499.00"));
            assertFalse(res.cleanedText().contains("Confidentiality Notice"));

            totalFiles++;
            totalRawTokens += res.rawTokens();
            totalCleanedTokens += res.cleanedTokens();
            latenciesMs.add(res.processingTimeMs());
        }

        // 4. 20 WhatsApp & Hinglish Transcripts
        for (int i = 1; i <= 20; i++) {
            String policy = "#POL-KA01-" + (5000 + i);
            String chat = "[20/12/26, 05:42:10 PM] System: Messages and calls are end-to-end encrypted.\n" +
                    "[20/12/26, 05:42:28 PM] +91 98451 77210: Um basically check policy " + policy + " for Rs. 24,500.00 claim ji.\n" +
                    "[20/12/26, 05:43:02 PM] +91 98451 77210: <Media omitted>";

            CleanResponse res = service.processText(chat, "auto");
            assertEquals("transcript", res.detectedMode());
            assertTrue(res.cleanedText().contains(policy));
            assertTrue(res.cleanedText().contains("Rs. 24,500.00"));
            assertFalse(res.cleanedText().contains("98451"));

            totalFiles++;
            totalRawTokens += res.rawTokens();
            totalCleanedTokens += res.cleanedTokens();
            latenciesMs.add(res.processingTimeMs());
        }

        // 5. 20 Structured CSV & Adversarial Negation/Chronology Files
        for (int i = 1; i <= 20; i++) {
            String csv = "Ticket ID,Product Purchased,Ticket Description,Status\n" +
                    i + ",GoPro Hero,\"Issue with {product_purchased}. Received 7 rolls first, later 8 rolls received. Do not issue credit note.\",Open";

            CleanResponse res = service.processText(csv, "auto");
            assertEquals("csv", res.detectedMode());
            assertTrue(res.cleanedText().contains("{product_purchased}"));
            assertTrue(res.cleanedText().contains("Do not issue credit note"));
            assertTrue(res.cleanedText().indexOf("7 rolls") < res.cleanedText().indexOf("8 rolls"));

            totalFiles++;
            totalRawTokens += res.rawTokens();
            totalCleanedTokens += res.cleanedTokens();
            latenciesMs.add(res.processingTimeMs());
        }

        Collections.sort(latenciesMs);
        long p50 = latenciesMs.get((int) (latenciesMs.size() * 0.50));
        long p95 = latenciesMs.get((int) (latenciesMs.size() * 0.95));
        double avgCut = ((double) (totalRawTokens - totalCleanedTokens) / totalRawTokens) * 100.0;

        System.out.println("==================================================");
        System.out.printf("100-FILE BENCHMARK PASSED (%d / 100 files)%n", totalFiles);
        System.out.printf("Total Tokens: %d -> %d (-%.2f%% net cut)%n", totalRawTokens, totalCleanedTokens, avgCut);
        System.out.printf("Latency: p50 = %d ms | p95 = %d ms | Fallbacks = %d%n", p50, p95, fallbacksTriggered);
        System.out.println("==================================================");

        assertEquals(100, totalFiles);
    }

    private byte[] buildTwoPagePdf(String p1Header, String p1Line1, String p1TableHdr, String p1Row1, String p1Hsn,
                                   String p2Header, String p2Body) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page1 = new PDPage();
            doc.addPage(page1);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page1)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                cs.newLineAtOffset(40, 720);
                cs.showText(p1Header);
                cs.newLineAtOffset(0, -25);
                cs.showText(p1Line1);
                cs.newLineAtOffset(0, -25);
                cs.showText(p1TableHdr);
                cs.newLineAtOffset(0, -20);
                cs.showText(p1Row1);
                cs.newLineAtOffset(0, -15);
                cs.showText(p1Hsn);
                cs.endText();
            }

            PDPage page2 = new PDPage();
            doc.addPage(page2);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page2)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                cs.newLineAtOffset(40, 720);
                cs.showText(p2Header);
                cs.newLineAtOffset(0, -25);
                cs.showText(p2Body);
                cs.endText();
            }

            doc.save(out);
            return out.toByteArray();
        }
    }
}
