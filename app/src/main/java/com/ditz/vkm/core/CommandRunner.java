package com.ditz.vkm.core;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Runs one argv command with a hard timeout and bounded output capture. */
public final class CommandRunner {
    private static final int DEFAULT_MAX = 256 * 1024;

    private CommandRunner() {
    }

    public static Result exec(String[] argv, int timeoutSec) {
        return exec(argv, timeoutSec, DEFAULT_MAX);
    }

    public static Result exec(String[] argv, int timeoutSec, int maxBytes) {
        long start = System.currentTimeMillis();
        Process p = null;
        try {
            if (Thread.currentThread().isInterrupted()) {
                return Result.fail("Command cancelled");
            }
            if (maxBytes < 1) {
                return Result.fail("Invalid output limit");
            }
            ProcessBuilder pb = new ProcessBuilder(argv);
            pb.redirectErrorStream(false);
            p = pb.start();
            final Process proc = p;
            final ByteArrayOutputStream ob = new ByteArrayOutputStream();
            final ByteArrayOutputStream eb = new ByteArrayOutputStream();
            AtomicBoolean incomplete = new AtomicBoolean();
            Thread t1 = reader(proc.getInputStream(), ob, maxBytes, incomplete);
            Thread t2 = reader(proc.getErrorStream(), eb, maxBytes, incomplete);
            t1.start();
            t2.start();
            boolean done = p.waitFor(Math.max(1, timeoutSec), TimeUnit.SECONDS);
            if (!done) {
                p.destroyForcibly();
                p.waitFor(1, TimeUnit.SECONDS);
            }
            t1.join(500);
            t2.join(500);
            int code = done && p.isAlive() == false ? safeExit(p) : -1;
            return new Result(code, new String(ob.toByteArray(), StandardCharsets.UTF_8),
                    new String(eb.toByteArray(), StandardCharsets.UTF_8), !done,
                    System.currentTimeMillis() - start, incomplete.get() || t1.isAlive() || t2.isAlive());
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            if (p != null) {
                p.destroyForcibly();
            }
            return new Result(-1, "", e.getMessage() == null ? e.toString() : e.getMessage(),
                    false, System.currentTimeMillis() - start);
        } finally {
            if (p != null) {
                p.destroyForcibly();
                try { p.getInputStream().close(); } catch (Exception ignored) { }
                try { p.getErrorStream().close(); } catch (Exception ignored) { }
                try { p.getOutputStream().close(); } catch (Exception ignored) { }
            }
        }
    }

    private static int safeExit(Process p) {
        try {
            return p.exitValue();
        } catch (IllegalThreadStateException e) {
            return -1;
        }
    }

    private static Thread reader(final InputStream in, final ByteArrayOutputStream sink, final int maxBytes,
                                 AtomicBoolean incomplete) {
        Thread t = new Thread(() -> {
            byte[] buf = new byte[4096];
            int total = 0;
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (n > maxBytes - total) {
                        incomplete.set(true);
                    }
                    if (total < maxBytes) {
                        int keep = Math.min(n, maxBytes - total);
                        sink.write(buf, 0, keep);
                        total += keep;
                    }
                }
            } catch (Exception ignored) {
                incomplete.set(true);
            } finally {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        });
        t.setDaemon(true);
        return t;
    }
}
