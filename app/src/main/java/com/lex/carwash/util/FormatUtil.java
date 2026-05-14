package com.lex.carwash.util;
import java.text.NumberFormat;
import java.util.Locale;

public class FormatUtil {
    private static final NumberFormat KES = NumberFormat.getCurrencyInstance(new Locale("sw", "KE"));

    public static String currency(double amount) {
        return String.format(Locale.getDefault(), "KES %,.0f", amount);
    }

    public static String formatReg(String raw) {
        if (raw == null) return "";
        return raw.trim().toUpperCase().replaceAll("\\s+", " ");
    }
}
