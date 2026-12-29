package com.ditz.vkm.core;

/** Outcome of one external command execution. */
public final class Result {
    public final int code;
    public final String out;
    public final String err;
    public final boolean timedOut;
    public final long ms;
    public final boolean incomplete;

    public Result(int code, String out, String err, boolean timedOut, long ms) {
        this(code, out, err, timedOut, ms, false);
    }

    public Result(int code, String out, String err, boolean timedOut, long ms, boolean incomplete) {
        this.code = code;
        this.out = out == null ? "" : out;
        this.err = err == null ? "" : err;
        this.timedOut = timedOut;
        this.ms = ms;
        this.incomplete = incomplete;
    }

    public boolean ok() {
        return code == 0 && !timedOut && !incomplete;
    }

    public String text() {
        return out.trim();
    }

    public static Result fail(String message) {
        return new Result(-1, "", message == null ? "failed" : message, false, 0);
    }
}
