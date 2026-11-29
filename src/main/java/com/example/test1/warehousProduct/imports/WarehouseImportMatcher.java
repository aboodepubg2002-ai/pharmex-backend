package com.example.test1.warehousProduct.imports;

import com.example.test1.product.Product;
import com.example.test1.warehousProduct.imports.WarehouseImportDTO.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative matching: exact normalized product name or UUID only.
 * Similar names are SUGGESTIONS ONLY, never applied without a warehouse user's selection.
 * Strength digits are retained and compared, never stripped.
 */
@Component
public class WarehouseImportMatcher {
    private static final Pattern NUMBERS = Pattern.compile("\\d+");
    private static final Map<String, List<String>> HEADERS = Map.of(
        "productId", List.of("productid", "productuuid", "معرفالمنتج", "معرفالدواء", "dawakomid"),
        "name", List.of("اسمالدواء", "اسمالمادة", "اسمالصنف", "اسمالمنتج", "الصنف", "المادة", "الدواء", "drugname", "productname", "nameen", "englishname", "namear", "arabicname", "itemname", "tradename", "commercialname", "genericname", "itemdescription", "drug", "designation", "name", "الاسمالتجاري", "اسمالمستحضر", "اسمالمادةالفعالة", "nameen", "englishname", "tradename"),
        "barcode", List.of("باركود", "الباركود", "رمزالصنف", "كودالصنف", "barcode", "ean", "gtin", "sku", "itemcode"),
        "price", List.of("السعر", "سعرالمبيع", "سعرالبيع", "سعرالجملة", "سعرالمستودع", "سعرالصنف", "sellingprice", "saleprice", "sellprice", "wholesaleprice", "unitprice", "priceperunit", "pricesyp", "pricesp", "syp", "price"),
        "quantity", List.of("الكمية", "العدد", "الرصيد", "المتوفر", "الكميةالمتوفرة", "الرصيدالمتاح", "كميةالمخزون", "qty", "quantity", "qtyavailable", "currentstock", "instock", "stockqty", "stockbalance", "units", "stock", "balance", "available")
    );

    public static int headerScore(List<String> headers) {
        Mapping map = inferMapping(headers);
        int result = 0;
        if (map.name() != null) result++;
        if (map.productId() != null) result++;
        if (map.barcode() != null) result++;
        if (map.price() != null) result++;
        if (map.quantity() != null) result++;
        return result;
    }

    public static Mapping inferMapping(List<String> headers) {
        return new Mapping(index(headers,"productId"), index(headers,"name"),
                index(headers,"barcode"), index(headers,"price"), index(headers,"quantity"));
    }

    private static Integer index(List<String> headers, String field) {
        var keys = HEADERS.get(field);
        for (int i = 0; i < headers.size(); i++) {
            String head = compact(headers.get(i));
            if (keys.contains(head)) return i;
        }
        for (int i = 0; i < headers.size(); i++) {
            String head = compact(headers.get(i));
            // Do not misinterpret purchase cost as warehouse's selling price.
            if (field.equals("price") && (head.contains("شراء") || head.contains("تكلفة") || head.contains("cost"))) continue;
            if (head.isBlank()) continue;
            for (String key : keys) {
                if (key.length() >= 5 && head.startsWith(key)) return i;
            }
        }
        return null;
    }

    private static String compact(String text) {
        return normalize(text).replace(" ", "");
    }

    public static String normalize(String input) {
        if (input == null) return "";
        String text = Normalizer.normalize(arabicDigits(input).toLowerCase(Locale.ROOT), Normalizer.Form.NFKC)
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
                .replace('ى', 'ي').replace('ـ', ' ');
        text = text.replaceAll("[\\u064B-\\u065F\\u0670]", "");
        text = text.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        return text.replaceAll("\\s+", " ");
    }

    public static String arabicDigits(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '٠' && c <= '٩') c = (char) ('0' + (c - '٠'));
            if (c >= '۰' && c <= '۹') c = (char) ('0' + (c - '۰'));
            out.append(c);
        }
        return out.toString();
    }

    public BigDecimal price(String value) {
        String raw = cleanNumber(value);
        if (raw.matches("\\d{1,3}(,\\d{3})+")) raw = raw.replace(",", "");
        else if (raw.matches("\\d+,\\d{1,2}")) raw = raw.replace(',', '.');
        if (raw.matches("\\d{1,3}(\\.\\d{3})+")) throw new IllegalArgumentException("Ambiguous decimal/group separator; use 1500 or 1500.00");
        if (!raw.matches("\\d+(\\.\\d{1,2})?")) throw new IllegalArgumentException("Price must be a positive number (maximum 2 decimals)");
        BigDecimal valueDecimal = new BigDecimal(raw);
        if (valueDecimal.signum() <= 0 || valueDecimal.precision() - valueDecimal.scale() > 13)
            throw new IllegalArgumentException("Price must be positive and within limits");
        return valueDecimal.setScale(2);
    }

    public Integer quantity(String value) {
        String raw = cleanNumber(value);
        if (raw.matches("\\d{1,3}(,\\d{3})+")) raw = raw.replace(",", "");
        if (!raw.matches("\\d+")) throw new IllegalArgumentException("Quantity must be a whole nonnegative number");
        try {
            int qty = Integer.parseInt(raw);
            if (qty > 1_000_000) throw new IllegalArgumentException("Quantity exceeds 1000000");
            return qty;
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Quantity is too large");
        }
    }

    private String cleanNumber(String value) {
        if (value == null) return "";
        return arabicDigits(value).replace("٫", ".").replace("٬", ",")
                .replaceAll("(?iu)\\s*(ل\\.?\\s*س\\.?|ليرة(?:\\s+سورية)?|SYP|S\\.?P\\.?)\\s*", "")
                .replaceAll("[\\s\u00A0]", "").trim();
    }

    public static final class CatalogIndex {
        private final Map<UUID, Product> ids = new HashMap<>();
        private final Map<String, List<Product>> exact = new HashMap<>();
        private final Map<String, List<Product>> byFirst = new HashMap<>();
        public CatalogIndex(List<Product> products) {
            for (Product p : products) {
                ids.put(p.getId(), p);
                for (String name : java.util.Arrays.asList(p.getNameAr(), p.getNameEn())) {
                    String key = normalize(name);
                    if (key.isBlank()) continue;
                    exact.computeIfAbsent(key, ignored -> new ArrayList<>()).add(p);
                    String first = key.split(" ")[0];
                    byFirst.computeIfAbsent(first, ignored -> new ArrayList<>()).add(p);
                }
            }
        }
        public Product byId(UUID id) { return ids.get(id); }
        public List<Product> exact(String name) { return exact.getOrDefault(normalize(name), List.of()).stream().distinct().toList(); }
        public List<Suggestion> suggest(String value) {
            String name = normalize(value);
            if (name.isBlank()) return List.of();
            String first = name.split(" ")[0];
            List<Product> candidates = byFirst.getOrDefault(first, List.of());
            Set<String> numberTokens = numbers(name);
            List<Suggestion> suggestions = new ArrayList<>();
            for (Product p : candidates.stream().distinct().limit(80).toList()) {
                String ar = normalize(p.getNameAr());
                String en = normalize(p.getNameEn());
                // Never suggest a different numeric strength, even as a close suggestion.
                if (!numbers(ar).equals(numberTokens) && !numbers(en).equals(numberTokens)) continue;
                int score = Math.max(similarity(name, ar), similarity(name, en));
                if (score >= 55) suggestions.add(new Suggestion(p.getId(), p.getNameAr(), p.getNameEn(), score));
            }
            return suggestions.stream().sorted(Comparator.comparingInt(Suggestion::score).reversed())
                    .limit(3).toList();
        }
    }

    private static Set<String> numbers(String name) {
        Set<String> found = new HashSet<>(); Matcher matcher = NUMBERS.matcher(name);
        while (matcher.find()) found.add(matcher.group());
        return found;
    }

    private static int similarity(String first, String second) {
        if (first.equals(second)) return 100;
        if (first.length() > 120 || second.length() > 120) return 0;
        int[] previous = new int[second.length() + 1];
        for (int j = 0; j <= second.length(); j++) previous[j] = j;
        for (int i = 1; i <= first.length(); i++) {
            int[] current = new int[second.length() + 1]; current[0] = i;
            for (int j = 1; j <= second.length(); j++) {
                int sub = first.charAt(i-1) == second.charAt(j-1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j-1] + 1, previous[j] + 1), previous[j-1] + sub);
            }
            previous = current;
        }
        return Math.round(100f * (1f - (float) previous[second.length()] / Math.max(first.length(), second.length())));
    }
}
