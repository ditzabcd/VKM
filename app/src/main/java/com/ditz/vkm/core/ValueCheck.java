package com.ditz.vkm.core;

import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Validation helpers for values written to kernel interfaces. */
public final class ValueCheck {
    private static final Pattern SAFE = Pattern.compile("^[A-Za-z0-9_.:+%, -]{1,64}$");
    private static final Pattern INT = Pattern.compile("^-?[0-9]{1,12}$");

    private ValueCheck() {
    }

    public static boolean safeValue(String v) {
        if (v == null || v.isEmpty() || v.length() > 64) {
            return false;
        }
        if (!v.equals(v.trim())) {
            return false;
        }
        if (v.contains("..") || v.contains("$(") || v.contains("`")) {
            return false;
        }
        return SAFE.matcher(v).matches();
    }

    public static boolean isInt(String v) {
        return v != null && INT.matcher(v.trim()).matches();
    }

    public static Long parseLong(String v) {
        if (!isInt(v)) {
            return null;
        }
        try {
            return Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean sameValue(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        a = selectedValue(a);
        b = selectedValue(b);
        if (a == null || b == null) {
            return false;
        }
        if (a.equals(b)) {
            return true;
        }
        Long la = parseLong(a);
        Long lb = parseLong(b);
        return la != null && la.equals(lb);
    }

    public static String selectedValue(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.matches("(?:[A-Za-z0-9_.:+%-]+\\s+)*\\[[A-Za-z0-9_.:+%-]+\\](?:\\s+[A-Za-z0-9_.:+%-]+)*")) {
            return value.substring(value.indexOf('[') + 1, value.indexOf(']'));
        }
        return safeValue(value) && !value.matches(".*\\s.*") ? value : null;
    }

    public static String validateIntRange(String v, long min, long max) {
        Long n = parseLong(v);
        if (n == null) {
            return "Not an integer";
        }
        if (n < min || n > max) {
            return "Out of range " + min + ".." + max;
        }
        return null;
    }

    public static String validateOneOf(String v, List<String> allowed) {
        if (v == null) {
            return "Empty value";
        }
        String t = v.trim();
        if (allowed == null || allowed.isEmpty() || !allowed.contains(t)) {
            return "Value not offered by driver";
        }
        return null;
    }

    public static String validateSafeValue(String v) {
        if (!safeValue(v)) {
            return "Unsafe value";
        }
        return null;
    }

    /** Driver tables only: never infer writable frequencies from the current clock. */
    public static long[] frequencyTable(String available, String timeInState) {
        TreeSet<Long> values = new TreeSet<>();
        if (available != null) {
            for (String token : available.trim().split("\\s+")) {
                Long value = parseLong(token);
                if (value != null && value > 0) values.add(value);
            }
        }
        if (values.isEmpty() && timeInState != null) {
            for (String line : timeInState.split("\\r?\\n")) {
                String[] fields = line.trim().split("\\s+");
                Long frequency = parseLong(fields[0]);
                if (fields.length == 2 && frequency != null && frequency > 0
                        && parseLong(fields[1]) != null && parseLong(fields[1]) >= 0) {
                    values.add(frequency);
                }
            }
        }
        long[] result = new long[values.size()];
        int index = 0;
        for (long value : values) result[index++] = value;
        return result;
    }
}
