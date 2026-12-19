package com.ditz.vkm.root;

/** Result of a single shell invocation. Immutable. */
public final class RootResult {

    public final String stdout;
    public final String stderr;
    public final int exitCode;
    public final boolean timedOut;

    public RootResult(String stdout, String stderr, int exitCode, boolean timedOut) {
        this.stdout = stdout == null ? "" : stdout;
        this.stderr = stderr == null ? "" : stderr;
        this.exitCode = exitCode;
        this.timedOut = timedOut;
    }

    public boolean ok() {
        return !timedOut && exitCode == 0;
    }

    /** Trimmed stdout; never null. */
    public String text() {
        return stdout.trim();
    }

    public static RootResult failed(String message) {
        return new RootResult("", message, -1, false);
    }

    @Override
    public String toString() {
        return "exit=" + exitCode + (timedOut ? " (timeout)" : "") + " out=" + text();
    }
}
