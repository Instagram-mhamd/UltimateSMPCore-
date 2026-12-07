package com.ultimatesmp.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NumberFormatter {

    private static final String[] SUFFIXES = {"", "K", "M", "B", "T", "Q", "Qi"};
    private static final Pattern PARSE_PATTERN = Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)([a-zA-Z]*)$");
    private static final DecimalFormat EXACT_FORMAT;
    private static final DecimalFormat COMPACT_FORMAT;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        EXACT_FORMAT = new DecimalFormat("#,##0.##", symbols);
        COMPACT_FORMAT = new DecimalFormat("0.##", symbols);
    }

    private NumberFormatter() {
    }

    public static String format(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        boolean negative = value < 0;
        double abs = Math.abs(value);
        if (abs < 1000.0) {
            String str = COMPACT_FORMAT.format(abs);
            return negative ? "-" + str : str;
        }
        int tier = 0;
        while (abs >= 1000.0 && tier < SUFFIXES.length - 1) {
            abs /= 1000.0;
            tier++;
        }
        if (abs >= 999.995 && tier < SUFFIXES.length - 1) {
            abs /= 1000.0;
            tier++;
        }
        String str = COMPACT_FORMAT.format(abs) + SUFFIXES[tier];
        return negative ? "-" + str : str;
    }

    public static String formatExact(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        return EXACT_FORMAT.format(value);
    }

    public static double parse(String rawInput) {
        if (rawInput == null) {
            return Double.NaN;
        }
        String cleaned = rawInput.trim().replace(",", "").replace("$", "");
        if (cleaned.isEmpty()) {
            return Double.NaN;
        }
        Matcher matcher = PARSE_PATTERN.matcher(cleaned);
        if (!matcher.matches()) {
            return Double.NaN;
        }
        double base;
        try {
            base = Double.parseDouble(matcher.group(1));
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
        if (Double.isNaN(base) || Double.isInfinite(base) || base < 0) {
            return Double.NaN;
        }
        String suffix = matcher.group(2).toUpperCase(Locale.ROOT);
        double multiplier = switch (suffix) {
            case "" -> 1.0;
            case "K" -> 1_000.0;
            case "M" -> 1_000_000.0;
            case "B" -> 1_000_000_000.0;
            case "T" -> 1_000_000_000_000.0;
            case "Q" -> 1_000_000_000_000_000.0;
            default -> Double.NaN;
        };
        if (Double.isNaN(multiplier)) {
            return Double.NaN;
        }
        double result = base * multiplier;
        return (Double.isNaN(result) || Double.isInfinite(result)) ? Double.NaN : result;
    }
}
