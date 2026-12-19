package com.ditz.vkm;

import android.app.Application;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/**
 * Crash only diagnostics: the last uncaught exception is written to
 * files/crash.txt so it can be read from a debug install. Nothing else is
 * logged, and no background work is started.
 */
public final class VkmApp extends Application {

    public static final String CRASH_FILE = "crash.txt";
    private static final int MAX_CHARS = 64 * 1024;

    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            String trace = format(error);
            write(trace);
            show(trace);
            if (previous != null) {
                previous.uncaughtException(thread, error);
            }
        });
    }

    private static String format(Throwable error) {
        StringWriter buffer = new StringWriter();
        error.printStackTrace(new PrintWriter(buffer));
        String text = buffer.toString();
        return text.length() > MAX_CHARS ? text.substring(0, MAX_CHARS) : text;
    }

    private void show(String trace) {
        try {
            startActivity(CrashActivity.intentFor(this, trace));
        } catch (Throwable ignored) {
            // The system crash dialog still runs through the previous handler.
        }
    }

    private void write(String text) {
        try {
            File file = new File(getFilesDir(), CRASH_FILE);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (Throwable ignored) {
            // Diagnostics must never replace the original crash.
        }
    }
}
