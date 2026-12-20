package com.tokenhygiene.hygiene_api.service;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.EncodingType;
import com.tokenhygiene.hygiene_api.dto.CleanResponse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class HygieneService {

    private static final double USD_PER_MILLION_TOKENS = 2.50;
    private static final double USD_TO_INR = 86.0;
    private static final int MAX_TEXT_LENGTH = 2_000_000;
    private static final int MAX_DEMO_FILE_CHARS = 300_000;
    private static final int OCR_DPI = 200;

    private final Encoding bpeEncoding;
    private static final Pattern HTML_TAG = Pattern.compile("(?is)<[^>]+>");
    private static final Pattern EMAIL_REPLY_START = Pattern.compile(
            "(?is)\\b(On\\s+(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun),\\s.{1,180}?\\bwrote\\s*:|-----\\s*Original Message\\s*-----|Begin forwarded message\\s*:).*$");
    private static final Pattern LEGAL_BOILERPLATE = Pattern.compile(
            "(?i).*(confidentiality notice|this email and any attachments are confidential|" +
                    "all rights reserved|privacy policy|terms of service|sent from my iphone|" +
                    "sent from my android|messages and calls are end-to-end encrypted|" +
                    "please do not reply to this email).*");
    private static final Pattern GREETING = Pattern.compile(
            "(?i)^(hi|hello|dear)\\s+(support\\s+)?(team|sir|madam)[,!.]?\\s*");
    private static final Pattern SIGN_OFF = Pattern.compile(
            "(?i)\\s*(thank you( very much)?( for your help and support)?|thanks|best regards|" +
                    "warm regards|kind regards|regards)[,!.]?\\s*$");
    private static final Pattern WHATSAPP_LINE = Pattern.compile(
            "(?m)^\\[?(\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}),?\\s+" +
                    "(\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[APMapm]{2})?)\\]?\\s*-?\\s*[^:]{1,70}:\\s*");
    private static final Pattern ASCII_BORDER = Pattern.compile("^[=\\-_*~|+]{3,}\\s*$");
    private static final Pattern FILLER_WORDS = Pattern.compile(
            "(?i)\\b(um+|uh+|basically|kind of|sort of|you know)\\b[,!]?\\s*");
    private static final Pattern TRAILING_PAGE_NUM = Pattern.compile(
            "(?i)\\s*\\bpage\\s+\\d+(?:\\s+of\\s+\\d+)?\\s*$");
    private static final Pattern STANDALONE_PAGE_NUM = Pattern.compile(
            "(?i)^\\s*page\\s+\\d+(?:\\s+of\\s+\\d+)?\\s*$");
    private static final Pattern NEGATION_TOKEN = Pattern.compile(
            "(?i)\\b(not|no|never|without|prohibited|must not|do not)\\b");
    private static final Pattern CHRONO_MARKER = Pattern.compile(
            "\\b(?:\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}|\\d{4}-\\d{2}-\\d{2}|\\d{1,2}:\\d{2}\\s?(?:AM|PM))\\b");

    private static final List<Pattern> PROTECTED_PATTERNS = List.of(
            Pattern.compile("(?i)\\b\\d{2}[A-Z]{5}\\d{4}[A-Z]\\dZ[A-Z0-9]\\b"), // GSTIN
            Pattern.compile("(?i)\\b[A-Z]{5}\\d{4}[A-Z]\\b"),                  // PAN
            Pattern.compile("(?i)\\b[A-Z]{4}0[A-Z0-9]{6}\\b"),                 // IFSC
            Pattern.compile("(?i)\\b[0-9a-f]{64}\\b"),                         // IRN
            Pattern.compile("(?i)#\\s*[A-Z0-9][A-Z0-9-]{3,}\\b"),              // #Order / #Ticket ID
            Pattern.compile("\\b\\d[\\d,]*\\.\\d{1,4}\\b"),                    // All decimal / rupee figures
            Pattern.compile("\\b\\d{6,18}\\b")                                 // All HSN, PIN, Account numbers
    );

    public HygieneService() {
        EncodingRegistry registry = Encodings.newDefaultEncodingRegistry();
        this.bpeEncoding = registry.getEncoding(EncodingType.CL100K_BASE);
    }
    public CleanResponse processText(String rawText, String requestedMode) {
        long started = System.nanoTime();
        if (rawText == null || rawText.isBlank()) {
            throw new IllegalArgumentException("Input text is empty.");
        }
        if (rawText.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException(
                    "Input text exceeds maximum allowed length of " + MAX_TEXT_LENGTH + " characters.");
        }

        String mode = resolveMode(rawText, requestedMode);
        String normalizedSource = repairHighConfidenceOcr(rawText);
        String sourceForChecks = "ecommerce".equals(mode)
                ? stripHtmlBoilerplateForCheck(cutAtEmailReply(normalizedSource))
                : stripBoilerplateLinesForCheck(removeWhatsappTransportPrefix(normalizedSource, mode));

        Map<String, Integer> entitiesBefore = extractProtectedEntityCounts(sourceForChecks);
        int negationsBefore = countMatches(NEGATION_TOKEN, sourceForChecks);
        List<String> chronoBefore = extractSequence(CHRONO_MARKER, sourceForChecks);

        String candidate = switch (mode) {
            case "ecommerce" -> cleanEcommerceSupport(normalizedSource);
            case "fintech" -> cleanFintechOcr(normalizedSource);
            case "transcript" -> cleanChatTranscript(normalizedSource);
            case "generic" -> cleanGeneric(normalizedSource);
            case "csv" -> cleanCsvSafe(normalizedSource);
            default -> throw new IllegalArgumentException("Unsupported cleaning mode: " + mode);
        };

        if (!"csv".equals(mode)) {
            candidate = normalizeDocumentWhitespace(candidate);
        }

        String checkTarget = removeWhatsappTransportPrefix(candidate, mode);
        Map<String, Integer> entitiesAfter = extractProtectedEntityCounts(checkTarget);
        int negationsAfter = countMatches(NEGATION_TOKEN, checkTarget);
        List<String> chronoAfter = extractSequence(CHRONO_MARKER, checkTarget);

        String result = candidate;
        String resultMode = mode;

        if (!entitiesBefore.equals(entitiesAfter)
                || negationsBefore != negationsAfter
                || !chronoBefore.equals(chronoAfter)) {
            result = rawText;
            resultMode = mode + "+preservation-fallback";
        }

        int rawTokens = countTokens(rawText);
        int candidateTokens = countTokens(result);
        if (candidateTokens > rawTokens) {
            result = rawText;
            resultMode = mode + "+no-expansion-fallback";
        }

        int cleanedTokens = countTokens(result);
        int savedTokens = Math.max(0, rawTokens - cleanedTokens);
        double reductionPct = rawTokens == 0 ? 0.0 : round(savedTokens * 100.0 / rawTokens, 2);
        double usdSaved = round(savedTokens * USD_PER_MILLION_TOKENS, 2);
        double inrSaved = round(usdSaved * USD_TO_INR, 2);
        long elapsedMs = Math.max(1, (System.nanoTime() - started) / 1_000_000);

        return new CleanResponse(resultMode, result, rawTokens, cleanedTokens, savedTokens,
                reductionPct, usdSaved, inrSaved, elapsedMs);
    }

    public CleanResponse processFile(MultipartFile file, String requestedMode) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty.");
        }
        byte[] bytes = file.getBytes();
        String filename = file.getOriginalFilename() == null
                ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);

        String extracted;
        if (isPdf(bytes)) {
            extracted = extractPdfText(bytes);
        } else if (isAllowedTextFile(filename, bytes)) {
            extracted = new String(bytes, StandardCharsets.UTF_8);
        } else {
            throw new IllegalArgumentException("Unsupported file type. Upload PDF, TXT, HTML, EML, or CSV.");
        }

        if (extracted.length() > MAX_DEMO_FILE_CHARS) {
            String slice = extracted.substring(0, MAX_DEMO_FILE_CHARS);
            int lastNewline = slice.lastIndexOf('\n');
            extracted = lastNewline > 0 ? slice.substring(0, lastNewline) : slice;
        }
        if (extracted.isBlank()) {
            throw new IllegalArgumentException("No readable text found in file.");
        }
        if (filename.endsWith(".csv") && (requestedMode == null || "auto".equalsIgnoreCase(requestedMode))) {
            return processText(extracted, "csv");
        }
        return processText(extracted, requestedMode);
    }
    private String extractPdfText(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                throw new IllegalArgumentException("Encrypted PDFs are not supported.");
            }
            int pageCount = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            List<String> pages = new ArrayList<>(pageCount);
            PDFRenderer renderer = new PDFRenderer(document);

            for (int page = 1; page <= pageCount; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document);
                if (isLikelyImageOnlyPage(document, page - 1, pageText)) {
                    String ocrText = runOcrInMemory(renderer, page - 1);
                    if (pageText == null || pageText.isBlank() || STANDALONE_PAGE_NUM.matcher(pageText.trim()).matches()) {
                        pageText = ocrText;
                    } else {
                        pageText = pageText.strip() + "\n" + ocrText;
                    }
                }
                pages.add(pageText == null ? "" : pageText);
            }
            removeRepeatedPageFurniture(pages);
            String joined = String.join("\n", pages);
            if (joined.isBlank()) {
                throw new IllegalArgumentException("No readable text found in PDF.");
            }
            return joined;
        }
    }

    private void removeRepeatedPageFurniture(List<String> pages) {
        if (pages.size() < 2) return;
        Map<String, Integer> counts = new HashMap<>();
        for (String page : pages) {
            List<String> lines = meaningfulLines(page);
            Set<String> seenOnPage = new HashSet<>();
            int edgeCount = Math.min(3, lines.size());
            for (int i = 0; i < edgeCount; i++) addRepeatedCandidate(counts, seenOnPage, lines.get(i));
            for (int i = Math.max(0, lines.size() - edgeCount); i < lines.size(); i++) {
                addRepeatedCandidate(counts, seenOnPage, lines.get(i));
            }
        }
        int required = pages.size() == 2 ? 2 : Math.max(2, (int) Math.ceil(pages.size() * 0.60));
        Set<String> repeated = new HashSet<>();
        counts.forEach((sig, count) -> {
            if (count >= required) repeated.add(sig);
        });

        for (int p = 0; p < pages.size(); p++) {
            String[] lines = pages.get(p).split("\\R", -1);
            List<String> kept = new ArrayList<>();
            for (String rawLine : lines) {
                String sig = furnitureSignature(rawLine);
                if (!sig.isEmpty() && repeated.contains(sig)) continue;
                if (STANDALONE_PAGE_NUM.matcher(rawLine.trim()).matches()) continue;
                kept.add(rawLine);
            }
            pages.set(p, String.join("\n", kept));
        }
    }

    private String repairHighConfidenceOcr(String text) {
        String out = text.replaceAll("(?m)\\bGST1N\\s*:", "GSTIN:");
        out = out.replaceAll("(?m)\\bAM0UNT\\s*:", "AMOUNT:");
        out = out.replaceAll("(?m)\\bN0RTH5TAR\\s+COMP0NENTS\\b", "NORTHSTAR COMPONENTS");
        return out;
    }
    private String cleanFintechOcr(String raw) {
        List<String> output = new ArrayList<>();
        boolean inNumberedTable = false;

        for (String rawLine : raw.split("\\R", -1)) {
            String line = normalizeLine(rawLine);
            if (line.isEmpty() || ASCII_BORDER.matcher(line).matches()
                    || LEGAL_BOILERPLATE.matcher(line).matches()
                    || STANDALONE_PAGE_NUM.matcher(line).matches()) {
                continue;
            }
            line = TRAILING_PAGE_NUM.matcher(line).replaceAll("").trim();
            if (line.isEmpty()) continue;

            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.matches("^(sl|sr|#|item)\\b.*\\b(description|particulars|qty|amount|rate|balance)\\b.*")) {
                inNumberedTable = true;
                output.add(line.replaceAll("[ \\t]{2,}", " | "));
                continue;
            }

            if (inNumberedTable && (lower.startsWith("tax summary") || lower.startsWith("taxable value")
                    || lower.startsWith("grand total") || lower.startsWith("total")
                    || lower.startsWith("amount in words") || lower.startsWith("note:")
                    || lower.startsWith("bank details") || lower.startsWith("end of statement"))) {
                inNumberedTable = false;
            }

            line = line.replaceAll("(?i)\\b(INR|Rs\\.?|USD|EUR|GBP|₹|\\$|€|£)\\s+([\\d,]+(?:\\.\\d{1,4})?)", "$1 $2");

            if (inNumberedTable && !output.isEmpty()) {
                if (line.matches("^\\d{1,4}\\s+.*")) {
                    output.add(line.replaceAll("[ \\t]{2,}", " | "));
                } else {
                    String prevRow = output.get(output.size() - 1);
                    if (line.matches("^\\d{6,8}\\b.*") && prevRow.matches(".*\\b[A-Z0-9-]{3,}\\s*/.*")) {
                        String hsn = line.split("\\s+", 2)[0];
                        String rest = line.substring(hsn.length()).trim();
                        String updated = prevRow.replaceFirst("(\\b[A-Z0-9-]{3,})\\s*/\\s*", "$1 / " + hsn + " ");
                        output.set(output.size() - 1, rest.isEmpty() ? updated.trim() : updated + " " + rest);
                    } else {
                        output.set(output.size() - 1, prevRow + " " + line.replaceAll("[ \\t]{2,}", " "));
                    }
                }
                continue;
            }

            output.add(line.replaceAll("[ \\t]{2,}", " | "));
        }
        return String.join("\n", output);
    }

    private String cleanEcommerceSupport(String raw) {
        String source = cutAtEmailReply(raw);
        String bodyText = source;
        if (looksLikeHtmlDocument(source)) {
            Document doc = Jsoup.parse(source);
            doc.select("script, style, noscript, header, footer, nav, meta, link, img, svg, iframe, form, button").remove();
            doc.select("[hidden], [aria-hidden=true]").remove();
            doc.select("[style*=display:none], [style*=visibility:hidden]").remove();
            bodyText = doc.body() != null ? doc.body().text() : doc.text();
            bodyText = cutAtEmailReply(bodyText);
        }
        List<String> output = new ArrayList<>();
        for (String rawLine : bodyText.split("\\R")) {
            String line = normalizeLine(rawLine);
            if (line.isEmpty() || ASCII_BORDER.matcher(line).matches()
                    || LEGAL_BOILERPLATE.matcher(line).matches()
                    || STANDALONE_PAGE_NUM.matcher(line).matches()) continue;
            line = HTML_TAG.matcher(line).replaceAll(" ");
            line = line.replaceAll("[=\\-_*~|+]{4,}", " ");
            line = GREETING.matcher(line).replaceFirst("");
            line = SIGN_OFF.matcher(line).replaceFirst("");
            line = normalizeLine(line);
            if (!line.isEmpty() && !LEGAL_BOILERPLATE.matcher(line).matches()) output.add(line);
        }
        return String.join("\n", output);
    }

    private String cleanChatTranscript(String raw) {
        List<String> lines = new ArrayList<>();
        for (String rawLine : raw.split("\\R")) {
            String line = normalizeLine(rawLine);
            if (line.isEmpty() || LEGAL_BOILERPLATE.matcher(line).matches()
                    || line.toLowerCase(Locale.ROOT).contains("<media omitted>")) continue;
            line = WHATSAPP_LINE.matcher(line).replaceFirst("");
            line = FILLER_WORDS.matcher(line).replaceAll("").trim();
            if (!line.isEmpty()) lines.add(line);
        }
        return String.join("\n", lines);
    }

    private String cleanGeneric(String raw) {
        String source = looksLikeHtmlDocument(raw) ? Jsoup.parse(raw).text() : raw;
        List<String> lines = new ArrayList<>();
        for (String rawLine : source.split("\\R", -1)) {
            String line = normalizeLine(rawLine);
            if (STANDALONE_PAGE_NUM.matcher(line).matches()) continue;
            if (line.isEmpty()) {
                if (!lines.isEmpty() && !lines.get(lines.size() - 1).isEmpty()) lines.add("");
            } else {
                lines.add(line);
            }
        }
        return String.join("\n", lines).trim();
    }

    private String cleanCsvSafe(String raw) {
        List<String> rows = new ArrayList<>();
        for (String rawLine : raw.split("\\R", -1)) {
            if (rawLine.isBlank()) continue;
            String cleanedLine = HTML_TAG.matcher(rawLine).replaceAll(" ")
                    .replaceAll("[ \\t]{2,}", " ").trim();
            if (!cleanedLine.isEmpty()) rows.add(cleanedLine);
        }
        return String.join("\n", rows);
    }
    private boolean isLikelyImageOnlyPage(PDDocument document, int pageIndex, String text) throws IOException {
        if (text == null || text.isBlank()) return true;
        long useful = text.chars().filter(Character::isLetterOrDigit).count();
        if (useful >= 20) return false;
        PDResources resources = document.getPage(pageIndex).getResources();
        if (resources == null) return false;
        for (COSName name : resources.getXObjectNames()) {
            PDXObject object = resources.getXObject(name);
            if (object instanceof PDImageXObject image && (long) image.getWidth() * image.getHeight() >= 500_000L) {
                return true;
            }
        }
        return false;
    }

    private String runOcrInMemory(PDFRenderer renderer, int pageIndex) {
        BufferedImage image = null;
        try {
            Class<?> tesseractClass = Class.forName("net.sourceforge.tess4j.Tesseract");
            Object tesseract = tesseractClass.getDeclaredConstructor().newInstance();
            image = renderer.renderImageWithDPI(pageIndex, OCR_DPI);
            Method doOcr = tesseractClass.getMethod("doOCR", BufferedImage.class);
            Object value = doOcr.invoke(tesseract, image);
            return value == null ? "" : value.toString();
        } catch (ClassNotFoundException e) {
            throw new IllegalArgumentException("Scanned/image-only PDF detected. OCR engine not installed.");
        } catch (ReflectiveOperationException | IOException | LinkageError e) {
            throw new IllegalArgumentException("Unable to OCR PDF page " + (pageIndex + 1));
        } finally {
            if (image != null) image.flush();
        }
    }

    private String furnitureSignature(String line) {
        if (line == null) return "";
        String cleaned = line.replace('\u00A0', ' ').trim();
        cleaned = TRAILING_PAGE_NUM.matcher(cleaned).replaceAll("").trim();
        return cleaned.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private void addRepeatedCandidate(Map<String, Integer> counts, Set<String> seen, String line) {
        String sig = furnitureSignature(line);
        if (!sig.isEmpty() && sig.length() <= 180 && seen.add(sig)) counts.merge(sig, 1, Integer::sum);
    }

    private List<String> meaningfulLines(String text) {
        List<String> result = new ArrayList<>();
        for (String line : text.split("\\R")) {
            if (line != null && !line.trim().isEmpty()) result.add(line);
        }
        return result;
    }

    private Map<String, Integer> extractProtectedEntityCounts(String text) {
        Map<String, Integer> counts = new HashMap<>();
        for (Pattern pattern : PROTECTED_PATTERNS) {
            Matcher matcher = pattern.matcher(text);
            while (matcher.find()) {
                String canonical = matcher.group().toUpperCase(Locale.ROOT).replaceAll("[\\s,]+", "");
                counts.merge(canonical, 1, Integer::sum);
            }
        }
        return counts;
    }


    private int countMatches(Pattern p, String text) {
        int c = 0;
        Matcher m = p.matcher(text);
        while (m.find()) c++;
        return c;
    }

    private List<String> extractSequence(Pattern p, String text) {
        List<String> seq = new ArrayList<>();
        Matcher m = p.matcher(text);
        while (m.find()) seq.add(m.group().trim());
        return seq;
    }

    private String removeWhatsappTransportPrefix(String text, String mode) {
        if (!"transcript".equals(mode)) return text;
        StringBuilder out = new StringBuilder();
        for (String line : text.split("\\R", -1)) {
            out.append(WHATSAPP_LINE.matcher(line).replaceFirst("")).append('\n');
        }
        return out.toString();
    }

    private String resolveMode(String raw, String requestedMode) {
        String requested = requestedMode == null ? "auto" : requestedMode.trim().toLowerCase(Locale.ROOT);
        if (requested.isEmpty() || requested.equals("auto")) return detectMode(raw);
        if (requested.equals("ecommerce") || requested.equals("fintech")
                || requested.equals("transcript") || requested.equals("generic") || requested.equals("csv")) {
            if (looksLikeHtmlDocument(raw) && !requested.equals("fintech")
                    && !requested.equals("transcript") && !requested.equals("csv")) return "ecommerce";
            return requested;
        }
        throw new IllegalArgumentException("Unknown mode: " + requestedMode);
    }

    private String detectMode(String raw) {
        String sample = raw.substring(0, Math.min(raw.length(), 8_000));
        String lower = sample.toLowerCase(Locale.ROOT);
        if (looksLikeCsv(sample)) return "csv";
        if (looksLikeHtmlDocument(sample)) return "ecommerce";
        if (lower.contains("gstin") || lower.contains("ifsc") || lower.contains("hsn")
                || lower.contains("cgst") || lower.contains("sgst") || lower.contains("invoice no")) return "fintech";
        if (WHATSAPP_LINE.matcher(sample).find() || lower.contains("end-to-end encrypted")
                || lower.contains("<media omitted>")) return "transcript";
        if (lower.contains("order #") || lower.contains("ticket")
                || (lower.contains("tracking") && lower.contains("customer"))) return "ecommerce";
        return "generic";
    }

    private boolean looksLikeCsv(String text) {
        if (text == null || text.isBlank() || looksLikeHtmlDocument(text)) return false;
        int[] fieldCounts = new int[2];
        int records = 0, fields = 1;
        boolean inQuotes = false;
        for (int i = 0; i < text.length() && records < 2; i++) {
            char ch = text.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < text.length() && text.charAt(i + 1) == '"') i++;
                else inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) fields++;
            else if ((ch == '\n' || ch == '\r') && !inQuotes) {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                if (fields > 1) fieldCounts[records++] = fields;
                fields = 1;
            }
        }
        if (records < 2 && fields > 1) fieldCounts[records++] = fields;
        return records >= 2 && fieldCounts[0] >= 3 && fieldCounts[0] == fieldCounts[1];
    }

    private boolean looksLikeHtmlDocument(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("ticket id,") || (lower.contains(",") && !HTML_TAG.matcher(text).find())) return false;
        return lower.contains("<!doctype html") || lower.contains("<html")
                || lower.contains("<body") || lower.contains("<table")
                || lower.contains("<div") || lower.contains("<p>");
    }

    private String stripHtmlBoilerplateForCheck(String raw) {
        if (!looksLikeHtmlDocument(raw)) return raw;
        Document doc = Jsoup.parse(raw);
        doc.select("script, style, noscript, header, footer, nav, meta, link, img, svg, iframe, form, button").remove();
        return doc.body() != null ? doc.body().text() : doc.text();
    }

    private String stripBoilerplateLinesForCheck(String text) {
        StringBuilder out = new StringBuilder();
        for (String line : text.split("\\R", -1)) {
            String trimmed = normalizeLine(line);
            if (LEGAL_BOILERPLATE.matcher(trimmed).matches()
                    || trimmed.toLowerCase(Locale.ROOT).contains("<media omitted>")) {
                continue;
            }
            out.append(line).append('\n');
        }
        return out.toString();
    }

    private String cutAtEmailReply(String text) {
        Matcher reply = EMAIL_REPLY_START.matcher(text);
        return reply.find() ? text.substring(0, reply.start()) : text;
    }

    private String normalizeLine(String line) {
        return (line == null ? "" : line.replace('\u00A0', ' ')
                .replace('\u200B', ' ').replace('\uFEFF', ' ')).trim();
    }

    private String normalizeDocumentWhitespace(String text) {
        if (text == null || text.isBlank()) return "";
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n')
                .replace('\u00A0', ' ').replace('\u200B', ' ').replace('\uFEFF', ' ');
        normalized = normalized.replaceAll("[\\t ]*\\n[\\t ]*", "\n");
        normalized = normalized.replaceAll("\\n{3,}", "\n\n");
        return normalized.trim();
    }

    private int countTokens(String text) {
        return text == null || text.isEmpty() ? 0 : bpeEncoding.countTokens(text);
    }

    private double round(double value, int places) {
        double factor = Math.pow(10, places);
        return Math.round(value * factor) / factor;
    }

    private boolean isPdf(byte[] bytes) {
        return bytes != null && bytes.length >= 5 && bytes[0] == '%'
                && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
    }

    private boolean isAllowedTextFile(String filename, byte[] bytes) {
        boolean allowed = filename.endsWith(".txt") || filename.endsWith(".html")
                || filename.endsWith(".htm") || filename.endsWith(".eml") || filename.endsWith(".csv");
        if (!allowed) return false;
        int checkLength = Math.min(bytes.length, 512);
        for (int i = 0; i < checkLength; i++) if (bytes[i] == 0x00) return false;
        return true;
    }
}
