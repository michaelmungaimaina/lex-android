package com.lex.carwash.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class DateUtil {
    private static final TimeZone EAT = TimeZone.getTimeZone("Africa/Nairobi");

    private static final SimpleDateFormat ISO     = fmt("yyyy-MM-dd'T'HH:mm:ss");
    private static final SimpleDateFormat DATE    = fmt("yyyy-MM-dd");
    private static final SimpleDateFormat DISPLAY = fmt("dd MMM yyyy HH:mm");
    private static final SimpleDateFormat TIME    = fmt("HH:mm");
    private static final SimpleDateFormat REF     = fmt("ddMMMyyyy");

    private static SimpleDateFormat fmt(String pattern) {
        SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.getDefault());
        sdf.setTimeZone(EAT);
        return sdf;
    }

    public static String toISO(long millis)     { return ISO.format(new Date(millis)); }
    public static String toDateOnly()           { return DATE.format(new Date()); }
    public static String toDateOnly(long millis){ return DATE.format(new Date(millis)); }
    public static String toDisplay(long millis) { return DISPLAY.format(new Date(millis)); }
    public static String toTimeOnly(long millis){ return TIME.format(new Date(millis)); }
    public static String toDepositRef(long ms)  { return REF.format(new Date(ms)).toUpperCase(); }
}
