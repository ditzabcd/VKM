package com.ditz.vkm.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Full-content reader for multi line /proc entries. Never needs root. */
public final class ProcFiles {

    private ProcFiles() {
    }

    public static String readAll(String path) {
        File file = new File(path);
        if (!file.isFile() || !file.canRead()) {
            return null;
        }
        StringBuilder sb = new StringBuilder(2048);
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (IOException | SecurityException e) {
            return null;
        }
        return sb.toString();
    }

    public static String firstLine(String path) {
        String all = readAll(path);
        if (all == null) {
            return null;
        }
        int newline = all.indexOf('\n');
        return (newline < 0 ? all : all.substring(0, newline)).trim();
    }

    public static long parseLong(String text, long fallback) {
        if (text == null) {
            return fallback;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
