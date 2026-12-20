package com.ditz.vkm.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Root abstraction for KernelSU, KernelSU Next, Magisk and APatch.
 * One short-lived "su -c" process per command, no persistent shell service.
 */
public final class RootShell {
    public static final class Entry {
        public final long time;
        public final String cmd;
        public final int code;
        public final boolean timedOut;
        public final long ms;

        Entry(long time, String cmd, int code, boolean timedOut, long ms) {
            this.time = time;
            this.cmd = cmd;
            this.code = code;
            this.timedOut = timedOut;
            this.ms = ms;
        }
    }

    private static final Object LOCK = new Object();
    private static final int MAX_HISTORY = 80;
    private static final ArrayDeque<Entry> HISTORY = new ArrayDeque<>();
    private static volatile boolean probed;
    private static volatile boolean available;
    private static volatile String provider = "None";
    private static volatile String detail = "";

    private RootShell() {
    }

    public static synchronized void reset() {
        probed = false;
        available = false;
        provider = "None";
        detail = "";
    }

    public static boolean available() {
        ensureProbe();
        return available;
    }

    public static String provider() {
        ensureProbe();
        return provider;
    }

    public static String detail() {
        ensureProbe();
        return detail;
    }

    private static void ensureProbe() {
        if (probed) {
            return;
        }
        synchronized (LOCK) {
            if (!probed) {
                probeLocked();
                probed = true;
            }
        }
    }

    private static void probeLocked() {
        String script = "id -u; "
                + "for d in /data/adb/ksu /data/adb/magisk /data/adb/ap; do [ -d \"$d\" ] && echo DIR:$d; done; "
                + "for b in /data/adb/ksu/bin/ksud /data/adb/magisk/magisk64 /data/adb/ap/apd; do [ -x \"$b\" ] && echo BIN:$b; done; "
                + "pm list packages 2>/dev/null | grep -Ei 'ksunext|kernelsu|magisk|apatch'; exit 0";
        Result r = CommandRunner.exec(new String[]{"su", "-c", script}, 6);
        String out = r.ok() ? r.out : "";
        String first = out.isEmpty() ? "" : out.split("\\R", 2)[0].trim();
        available = r.ok() && "0".equals(first);
        if (!available) {
            provider = "None";
            detail = r.timedOut ? "root probe timed out" : (r.err.trim().isEmpty() ? "su denied or missing" : r.err.trim());
            return;
        }
        String lower = out.toLowerCase(Locale.ROOT);
        if (lower.contains("com.rifsxd.ksunext") || lower.contains("next")) {
            provider = "KernelSU Next";
        } else if (lower.contains("kernelsu") || lower.contains("/data/adb/ksu")) {
            provider = "KernelSU";
        } else if (lower.contains("magisk") || lower.contains("/data/adb/magisk")) {
            provider = "Magisk";
        } else if (lower.contains("apatch") || lower.contains("/data/adb/ap")) {
            provider = "APatch";
        } else {
            provider = "Root";
        }
        detail = "uid 0 (" + provider + ")";
    }

    /** Executes one command through su. Requires internal callers only. */
    public static Result su(String cmd, int timeoutSec) {
        if (!available()) {
            return Result.fail("root unavailable");
        }
        Result r = CommandRunner.exec(new String[]{"su", "-c", cmd}, timeoutSec);
        synchronized (HISTORY) {
            HISTORY.addFirst(new Entry(System.currentTimeMillis(), cmd, r.code, r.timedOut, r.ms));
            while (HISTORY.size() > MAX_HISTORY) {
                HISTORY.removeLast();
            }
        }
        return r;
    }

    public static Result su(String cmd) {
        return su(cmd, 8);
    }

    public static List<Entry> history() {
        synchronized (HISTORY) {
            return new ArrayList<>(HISTORY);
        }
    }
}
