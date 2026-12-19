package com.ditz.vkm.root;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** RootShell backed by the standard {@code su -c} entry point. */
public final class SuShell implements RootShell {

    private final String suBinary;

    public SuShell() {
        this("su");
    }

    public SuShell(String suBinary) {
        this.suBinary = suBinary;
    }

    @Override
    public RootResult exec(String command, long timeoutMs) {
        Process process;
        try {
            process = new ProcessBuilder(suBinary, "-c", command)
                    .redirectErrorStream(false)
                    .start();
        } catch (IOException e) {
            return RootResult.failed("cannot start su: " + e.getMessage());
        }

        StringBuilder out = new StringBuilder();
        StringBuilder err = new StringBuilder();
        Thread outReader = drain(process.getInputStream(), out);
        Thread errReader = drain(process.getErrorStream(), err);
        long timeout = Math.max(200L, timeoutMs);

        try {
            boolean finished = process.waitFor(timeout, TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroy();
                if (!process.waitFor(400, TimeUnit.MILLISECONDS)) {
                    process.destroyForcibly();
                }
                join(outReader);
                join(errReader);
                return new RootResult(out.toString(), err.toString(), -1, true);
            }
            join(outReader);
            join(errReader);
            return new RootResult(out.toString(), err.toString(), process.exitValue(), false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            return new RootResult(out.toString(), err.toString(), -1, true);
        } catch (IllegalThreadStateException e) {
            process.destroyForcibly();
            return new RootResult(out.toString(), err.toString(), -1, true);
        }
    }

    private static Thread drain(final InputStream in, final StringBuilder sink) {
        Thread thread = new Thread(() -> {
            try (BufferedReader reader =
                         new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                boolean first = true;
                while ((line = reader.readLine()) != null) {
                    if (!first) {
                        sink.append('\n');
                    }
                    sink.append(line);
                    first = false;
                }
            } catch (IOException ignored) {
                // Stream closed by process teardown; nothing to report.
            }
        }, "vkm-shell-reader");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static void join(Thread thread) {
        try {
            thread.join(600);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
