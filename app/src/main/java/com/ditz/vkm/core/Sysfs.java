package com.ditz.vkm.core;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Path-validated kernel interface I/O. Reads work unprivileged when permitted. */
public final class Sysfs {
    private static final Pattern PATH = Pattern.compile("^/(sys|proc)/[A-Za-z0-9_./:@+-]+$");
    private static final int MAX_BYTES = 256 * 1024;

    private Sysfs() {
    }

    public static boolean validPath(String p) {
        if (p == null || p.contains("..") || p.contains("//")) {
            return false;
        }
        return PATH.matcher(p).matches();
    }

    public static boolean writablePath(String p) {
        return validPath(p) && (p.startsWith("/sys/") || p.startsWith("/proc/sys/")
                || p.startsWith("/proc/gpufreqv2/") || p.startsWith("/proc/gpufreq/")
                || p.startsWith("/proc/touchpanel/"));
    }

    public static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    public static String read(String path) {
        if (!validPath(path)) {
            return null;
        }
        if (RootShell.available()) {
            Result r = RootShell.su("cat " + quote(path) + " 2>/dev/null", 4);
            if (r.ok()) {
                String v = r.out.trim();
                return v.isEmpty() ? null : v;
            }
            return null;
        }
        return directRead(path);
    }

    public static Map<String, String> readMany(List<String> paths) {
        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        List<String> safe = new ArrayList<>();
        for (String p : paths) {
            if (p != null && validPath(p) && !safe.contains(p)) {
                safe.add(p);
            }
        }
        if (safe.isEmpty()) {
            return out;
        }
        if (!RootShell.available()) {
            for (String p : safe) {
                out.put(p, directRead(p));
            }
            return out;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < safe.size(); i++) {
            if (i > 0) {
                sb.append("; ");
            }
            sb.append("printf '\\n@@VKM").append(i).append("@@\\n'; cat ")
                    .append(quote(safe.get(i))).append(" 2>/dev/null; printf '\\n@@END")
                    .append(i).append("@@%s\\n' \"$?\"");
        }
        Result r = RootShell.su(sb.toString(), 10);
        return parseBatch(safe, r.ok() ? r.out : null);
    }

    static Map<String, String> parseBatch(List<String> safe, String body) {
        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        if (body == null) {
            body = "";
        }
        for (int i = 0; i < safe.size(); i++) {
            String start = "\n@@VKM" + i + "@@\n";
            int a = body.indexOf(start);
            if (a < 0) {
                out.put(safe.get(i), null);
                continue;
            }
            a += start.length();
            String end = "\n@@END" + i + "@@";
            int b = body.indexOf(end, a);
            if (b < 0 || !body.startsWith("0\n", b + end.length())) {
                out.put(safe.get(i), null);
                continue;
            }
            String chunk = body.substring(a, b).trim();
            out.put(safe.get(i), chunk.isEmpty() ? null : chunk);
        }
        return out;
    }

    public static List<String> list(String dir) {
        if (!validPath(dir)) {
            return Collections.emptyList();
        }
        List<String> names = new ArrayList<>();
        if (RootShell.available()) {
            Result r = RootShell.su("ls -1 " + quote(dir) + " 2>/dev/null", 5);
            if (r.ok()) {
                for (String line : r.out.split("\\R")) {
                    String s = line.trim();
                    if (!s.isEmpty()) {
                        names.add(s);
                    }
                }
                Collections.sort(names);
                return names;
            }
        }
        File f = new File(dir);
        String[] arr = f.list();
        if (arr != null) {
            names.addAll(Arrays.asList(arr));
            Collections.sort(names);
        }
        return names;
    }

    public static boolean exists(String path) {
        if (!validPath(path)) {
            return false;
        }
        if (new File(path).exists()) {
            return true;
        }
        if (!RootShell.available()) {
            return false;
        }
        return RootShell.su("test -e " + quote(path), 3).ok();
    }

    public static boolean write(String path, String value) {
        if (!writablePath(path) || !ValueCheck.safeValue(value) || !RootShell.available()) {
            return false;
        }
        Result r = RootShell.su("printf '%s\\n' " + quote(value) + " > " + quote(path), 5);
        return r.ok();
    }

    public static boolean canWrite(String path) {
        return writablePath(path) && RootShell.available()
                && RootShell.su("test -w " + quote(path), 3).ok();
    }

    /** Direct read used only when root is unavailable; null if SELinux denies it. */
    public static String directRead(String path) {
        if (!validPath(path)) {
            return null;
        }
        try (FileInputStream in = new FileInputStream(path)) {
            byte[] buf = new byte[8192];
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            int n;
            while ((n = in.read(buf)) > 0) {
                if (n > MAX_BYTES - bo.size()) {
                    return null;
                }
                bo.write(buf, 0, n);
            }
            String v = new String(bo.toByteArray(), StandardCharsets.UTF_8).trim();
            return v.isEmpty() ? null : v;
        } catch (Exception e) {
            return null;
        }
    }
}
