package com.ditz.vkm.sysfs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Immutable description of a kernel tunable node. Pure Java so it can be
 * unit tested without Android.
 */
public final class NodeSpec {

    public static final int KIND_INTEGER = 0;
    public static final int KIND_CHOICE = 1;
    public static final int KIND_TEXT = 2;

    /** Characters allowed in any kernel value VKM writes. */
    public static final Pattern SAFE_VALUE = Pattern.compile("[A-Za-z0-9_.:+\\-]{1,64}");
    private static final Pattern SAFE_PATH =
            Pattern.compile("/[A-Za-z0-9_./:+\\-]{1,200}");

    public final String id;
    public final String label;
    public final String path;
    public final String unit;
    public final int kind;
    public final long min;
    public final long max;
    public final List<String> allowed;
    public final boolean writable;

    private NodeSpec(String id, String label, String path, String unit, int kind,
                     long min, long max, List<String> allowed, boolean writable) {
        this.id = id;
        this.label = label;
        this.path = path;
        this.unit = unit == null ? "" : unit;
        this.kind = kind;
        this.min = min;
        this.max = max;
        this.allowed = Collections.unmodifiableList(new ArrayList<>(allowed));
        this.writable = writable;
    }

    public static NodeSpec integer(String id, String label, String path, long min, long max,
                                   String unit, boolean writable) {
        return integer(id, label, path, min, max, Collections.emptyList(), unit, writable);
    }

    public static NodeSpec integer(String id, String label, String path, long min, long max,
                                   List<String> allowed, String unit, boolean writable) {
        return new NodeSpec(id, label, path, unit, KIND_INTEGER, min, max,
                allowed == null ? Collections.emptyList() : allowed, writable);
    }

    public static NodeSpec choice(String id, String label, String path, List<String> allowed,
                                  boolean writable) {
        return new NodeSpec(id, label, path, "", KIND_CHOICE, 0, 0,
                allowed == null ? Collections.emptyList() : allowed, writable);
    }

    public static NodeSpec text(String id, String label, String path, boolean writable) {
        return new NodeSpec(id, label, path, "", KIND_TEXT, 0, 0,
                Collections.emptyList(), writable);
    }

    /** True when writes to this path are permitted by VKM at all. */
    public static boolean isSafePath(String path) {
        if (path == null || !SAFE_PATH.matcher(path).matches()) {
            return false;
        }
        if (path.contains("..")) {
            return false;
        }
        return path.startsWith("/sys/") || path.startsWith("/proc/sys/");
    }

    public static boolean isSafeValue(String value) {
        return value != null && SAFE_VALUE.matcher(value).matches();
    }

    /**
     * @return null when the value may be written, otherwise a human readable
     * reason why it was rejected.
     */
    public String validate(String value) {
        if (value == null) {
            return "no value";
        }
        String v = value.trim();
        if (v.isEmpty()) {
            return "value is empty";
        }
        if (!v.equals(value)) {
            return "value has surrounding whitespace";
        }
        if (!isSafeValue(v)) {
            return "value contains unsupported characters";
        }
        if (!writable) {
            return "read-only on this device";
        }
        if (!isSafePath(path)) {
            return "unsupported node path";
        }
        switch (kind) {
            case KIND_INTEGER:
                long parsed;
                try {
                    parsed = Long.parseLong(v);
                } catch (NumberFormatException e) {
                    return "not a number";
                }
                if (parsed < min || parsed > max) {
                    return "out of range (" + min + ".." + max + ")";
                }
                if (!allowed.isEmpty() && !allowed.contains(v)) {
                    return "value not offered by the driver";
                }
                return null;
            case KIND_CHOICE:
                if (allowed.isEmpty()) {
                    return "no accepted values reported by the driver";
                }
                return allowed.contains(v) ? null : "value not supported by the driver";
            default:
                return null;
        }
    }

    public boolean allows(String value) {
        return value != null && validate(value) == null;
    }

    @Override
    public String toString() {
        return label + " (" + path + ")";
    }
}
