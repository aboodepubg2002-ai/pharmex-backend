package com.example.test1.warehousProduct.imports;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;

/** Bounded parser: XLS/XLSX (Apache POI), CSV (UTF-8 or Windows-1256). */
@Component
public class WarehouseImportParser {
    public static final int MAX_BYTES = 8 * 1024 * 1024;
    public static final int MAX_ROWS = 5000;
    private static final int MAX_COLUMNS = 40;

    public record InputRow(int sourceLine, List<String> cells) {}
    public record Parsed(List<String> headers, List<InputRow> rows) {}
    private record Line(int number, List<String> cells) {}

    public static final int BULK_MAX_BYTES = 24 * 1024 * 1024;
    public static final int BULK_MAX_ROWS = 30000;
    public static final int BULK_XLSX_MAX_BYTES = 12 * 1024 * 1024;

    public Parsed parse(MultipartFile upload) {
        return parseBounded(upload, MAX_BYTES, MAX_ROWS);
    }

    /** Larger file, bounded; the staging service splits rows into small review batches. */
    public Parsed parseLarge(MultipartFile upload) {
        if (upload != null && upload.getOriginalFilename() != null
                && !upload.getOriginalFilename().toLowerCase(Locale.ROOT).endsWith(".csv")
                && upload.getSize() > BULK_XLSX_MAX_BYTES) {
            bad("Excel is limited to 12 MB to protect server memory. Export as CSV for up to 24 MB.");
        }
        return parseBounded(upload, BULK_MAX_BYTES, BULK_MAX_ROWS);
    }

    private Parsed parseBounded(MultipartFile upload, int maxBytes, int maxRows) {
        if (upload == null || upload.isEmpty()) bad("Select a non-empty Excel/CSV file");
        if (upload.getSize() > maxBytes) bad("File exceeds safe upload limit. CSV: 24 MB, Excel: 12 MB.");
        String name = Optional.ofNullable(upload.getOriginalFilename()).orElse("");
        String ext = name.toLowerCase(Locale.ROOT);
        if (!(ext.endsWith(".xlsx") || ext.endsWith(".xls") || ext.endsWith(".csv"))) {
            bad("Only .xlsx, .xls, .csv files are supported");
        }
        try {
            byte[] bytes = upload.getBytes();
            List<Line> lines = ext.endsWith(".csv") ? parseCsv(bytes, maxRows) : parseExcel(bytes, maxRows);
            if (lines.isEmpty()) bad("File has no data rows");

            int headerAt = 0, bestScore = -1;
            for (int i = 0; i < Math.min(lines.size(), 15); i++) {
                int score = WarehouseImportMatcher.headerScore(lines.get(i).cells());
                if (score > bestScore) { bestScore = score; headerAt = i; }
            }
            // Avoid mistaking a filename/title line for header.
            if (bestScore < 2) headerAt = 0;
            // Headerless numeric price/quantity exports: preserve the first product row.
            boolean headerless = bestScore == 0 && looksLikeData(lines.get(0).cells());
            List<String> headers = headerless
                    ? java.util.stream.IntStream.range(0, lines.get(0).cells().size())
                        .mapToObj(i -> "Column " + (i + 1)).toList()
                    : lines.get(headerAt).cells().stream().map(String::trim).toList();
            if (headers.isEmpty()) bad("Missing file header row");
            List<InputRow> rows = new ArrayList<>();
            for (int i = headerless ? 0 : headerAt + 1; i < lines.size(); i++) {
                Line line = lines.get(i);
                if (line.cells().stream().allMatch(String::isBlank)) continue;
                rows.add(new InputRow(line.number(), List.copyOf(line.cells())));
                if (rows.size() > maxRows) bad("Too many rows. Split the source file and retry.");
            }
            if (rows.isEmpty()) bad("File has headers but no product rows");
            return new Parsed(headers, rows);
        } catch (ResponseStatusException error) {
            throw error;
        } catch (Exception error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Could not read file. Please save again as Excel/CSV with a valid header", error);
        }
    }

    private boolean looksLikeData(List<String> cells) {
        if (cells.size() < 3) return false;
        int numeric = 0;
        for (int i = 1; i < Math.min(cells.size(), 6); i++) {
            String cell = cells.get(i).trim().replace(',', '.');
            if (cell.matches("[0-9]+(?:\\.[0-9]{1,2})?")) numeric++;
        }
        return numeric >= 2 && !cells.get(0).isBlank();
    }

    private List<Line> parseCsv(byte[] bytes, int maxRows) throws IOException {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ex) {
            // Common legacy Arabic Windows exports; report this fallback in the README.
            text = Charset.forName("windows-1256").decode(ByteBuffer.wrap(bytes)).toString();
        }
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        char delimiter = delimiter(text);
        List<Line> out = new ArrayList<>();
        try (CSVParser parser = CSVFormat.DEFAULT.builder().setDelimiter(delimiter)
                .setIgnoreEmptyLines(true).get().parse(new StringReader(text))) {
            for (CSVRecord row : parser) {
                if (row.size() > MAX_COLUMNS) bad("Max 40 columns supported");
                List<String> vals = new ArrayList<>();
                for (String value : row) vals.add(capped(value));
                out.add(new Line((int) Math.min(row.getRecordNumber(), Integer.MAX_VALUE), vals));
                if (out.size() > maxRows + 20) bad("Too many rows. Split the source file and retry.");
            }
        }
        return out;
    }

    private char delimiter(String csv) {
        String first = csv.lines().limit(5).filter(s -> !s.isBlank()).findFirst().orElse("");
        char selected = ','; int best = -1;
        for (char candidate : new char[]{';', '\t', ','}) {
            int count = 0; boolean quoted = false;
            for (char c : first.toCharArray()) {
                if (c == '"') quoted = !quoted;
                if (!quoted && c == candidate) count++;
            }
            if (count > best) { best = count; selected = candidate; }
        }
        return selected;
    }

    private List<Line> parseExcel(byte[] bytes, int maxRows) throws IOException {
        List<Line> out = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            Sheet sheet = null;
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                if (workbook.getSheetAt(i).getPhysicalNumberOfRows() > 1) {
                    sheet = workbook.getSheetAt(i); break;
                }
            }
            if (sheet == null) bad("No populated sheet found");
            for (Row row : sheet) {
                if (row.getRowNum() > maxRows + 40) bad("Too many rows. Split the source file and retry.");
                int width = Math.min(MAX_COLUMNS, Math.max(0, row.getLastCellNum()));
                if (row.getLastCellNum() > MAX_COLUMNS) bad("Max 40 columns supported");
                List<String> vals = new ArrayList<>(width);
                for (int c = 0; c < width; c++) {
                    Cell cell = row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    if (cell == null) { vals.add(""); continue; }
                    // Never evaluate uploaded formulas. Formula values need manual re-export to values.
                    vals.add(cell.getCellType() == CellType.FORMULA ? "[FORMULA_NOT_ALLOWED]"
                            : capped(formatter.formatCellValue(cell)));
                }
                out.add(new Line(row.getRowNum() + 1, vals));
            }
        }
        return out;
    }

    private String capped(String input) {
        String val = input == null ? "" : input.trim();
        if (val.length() > 500) bad("Cell exceeds 500 characters");
        return val;
    }

    private static void bad(String message) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
