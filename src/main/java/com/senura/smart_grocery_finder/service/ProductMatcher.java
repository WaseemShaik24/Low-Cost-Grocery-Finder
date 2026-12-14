package com.senura.smart_grocery_finder.service;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ProductMatcher {

    private static final Pattern PACK_PATTERN = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(kg|kilograms?|g|gm|gms|grams?|l|ltr|litre|litres|liter|liters|ml|pcs|pieces?|pack|dozen)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "fresh", "pure", "the", "and", "with", "for", "pack", "pouch", "bottle", "jar",
            "big", "bellary", "ooty", "yelakki", "farm", "country", "shudh", "chakki",
            "pasteurised", "cream", "beauty", "strong", "teeth", "disinfectant", "surface", "cleaner"
    );

    // Mutually exclusive product variants that must never be conflated
    private static final List<Set<String>> VARIANT_GROUPS = List.of(
            Set.of("top load", "front load", "easy wash"),
            Set.of("salted", "unsalted"),
            Set.of("toned", "double toned", "full cream", "skim"),
            Set.of("basmati", "ponni", "sona masoori", "idli rice"),
            Set.of("sunflower", "gingelly", "sesame", "groundnut", "mustard", "olive", "coconut"),
            Set.of("instant", "filter"),
            Set.of("boiled", "raw", "steamed")
    );

    public boolean isExactMatch(
            String targetName,
            String targetBrand,
            String targetUnitSize,
            String candidateName,
            String candidateBrand,
            String candidateWeight) {

        if (candidateName == null || candidateName.isBlank()) {
            return false;
        }

        // 1. Package size & quantity must match strictly
        String targetPack = normalizePackSize(targetUnitSize);
        String candidatePack = normalizePackSize(
                (candidateWeight != null && !candidateWeight.isBlank()) ? candidateWeight : candidateName);

        if (targetPack != null) {
            if (candidatePack == null || !targetPack.equals(candidatePack)) {
                return false;
            }
        }

        // 2. Variant conflict check (e.g. Top Load vs Front Load, Sunflower vs Gingelly)
        if (hasVariantConflict(targetName, candidateName)) {
            return false;
        }

        // 3. Brand check when both are known (ignore generic placeholder brands)
        if (isMeaningfulBrand(targetBrand) && isMeaningfulBrand(candidateBrand)) {
            String tb = targetBrand.trim().toLowerCase(Locale.ROOT);
            String cb = candidateBrand.trim().toLowerCase(Locale.ROOT);
            if (!cb.contains(tb) && !tb.contains(cb) && !candidateName.toLowerCase(Locale.ROOT).contains(tb)) {
                return false;
            }
        }

        // 4. Product name token overlap (include brand in candidate text since platforms often put brand in separate field)
        Set<String> targetTokens = extractTokens(targetName);
        String candidateFull = (candidateBrand != null && !candidateBrand.isBlank())
                ? candidateName + " " + candidateBrand
                : candidateName;
        Set<String> candidateTokens = extractTokens(candidateFull);
        if (targetTokens.isEmpty()) {
            return false;
        }

        long matched = targetTokens.stream().filter(candidateTokens::contains).count();
        double ratio = (double) matched / targetTokens.size();
        return ratio >= 0.5 && matched >= 1;
    }

    private boolean hasVariantConflict(String targetName, String candidateName) {
        String t = targetName.toLowerCase(Locale.ROOT);
        String c = candidateName.toLowerCase(Locale.ROOT);
        for (Set<String> group : VARIANT_GROUPS) {
            List<String> tMatches = group.stream().filter(t::contains).toList();
            List<String> cMatches = group.stream().filter(c::contains).toList();
            if (!tMatches.isEmpty() && !cMatches.isEmpty()) {
                boolean anyShared = tMatches.stream().anyMatch(cMatches::contains);
                if (!anyShared) {
                    return true;
                }
            }
        }
        return false;
    }

    public String normalizePackSize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = raw.toLowerCase(Locale.ROOT).trim();

        // Handle multipacks like "3 x 100 g" -> "300g"
        Matcher multi = Pattern.compile("(\\d+)\\s*x\\s*(\\d+(?:\\.\\d+)?)\\s*(g|gm|ml)\\b").matcher(cleaned);
        if (multi.find()) {
            int count = Integer.parseInt(multi.group(1));
            double qty = Double.parseDouble(multi.group(2)) * count;
            String unit = multi.group(3).startsWith("m") ? "ml" : "g";
            return formatQty(qty) + unit;
        }

        Matcher m = PACK_PATTERN.matcher(cleaned);
        if (!m.find()) {
            return null;
        }
        double val = Double.parseDouble(m.group(1));
        String unit = m.group(2).toLowerCase(Locale.ROOT);

        if (unit.startsWith("kg") || unit.startsWith("kilogram")) {
            return formatQty(val * 1000.0) + "g";
        }
        if (unit.equals("g") || unit.startsWith("gm") || unit.startsWith("gram")) {
            return formatQty(val) + "g";
        }
        if (unit.equals("l") || unit.startsWith("ltr") || unit.startsWith("lit")) {
            return formatQty(val * 1000.0) + "ml";
        }
        if (unit.equals("ml")) {
            return formatQty(val) + "ml";
        }
        if (unit.equals("dozen")) {
            return formatQty(val * 12.0) + "pcs";
        }
        if (unit.startsWith("pc") || unit.startsWith("piece")) {
            return formatQty(val) + "pcs";
        }
        return formatQty(val) + unit;
    }

    private String formatQty(double val) {
        if (val == Math.floor(val)) {
            return String.valueOf((long) val);
        }
        return String.valueOf(val);
    }

    private boolean isMeaningfulBrand(String brand) {
        if (brand == null || brand.isBlank()) return false;
        String b = brand.trim().toLowerCase(Locale.ROOT);
        return !b.equals("generic") && !b.equals("farm fresh") && !b.equals("local");
    }

    private Set<String> extractTokens(String text) {
        Set<String> tokens = new HashSet<>();
        for (String tok : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (tok.length() >= 3 && !STOP_WORDS.contains(tok) && !tok.matches("\\d+")) {
                tokens.add(singularize(tok));
            }
        }
        return tokens;
    }

    private String singularize(String word) {
        if (word.endsWith("oes") && word.length() > 4) {
            return word.substring(0, word.length() - 2); // tomatoes -> tomato, potatoes -> potato
        }
        if (word.endsWith("s") && !word.endsWith("ss") && word.length() > 3) {
            return word.substring(0, word.length() - 1); // onions -> onion, bananas -> banana
        }
        return word;
    }
}
