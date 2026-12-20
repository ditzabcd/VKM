package com.ditz.vkm.core;

/**
 * Safe configuration engine: read old value, validate, write, read back,
 * verify and roll back when the driver did not accept the value.
 */
public final class SafeConfig {
    public interface Backend {
        String read(String path);

        boolean write(String path, String value);
    }

    public interface Validator {
        /** Returns null when valid, otherwise the rejection reason. */
        String validate(String value);
    }

    public static final class Outcome {
        public final boolean ok;
        public final String message;
        public final String oldValue;
        public final String applied;

        Outcome(boolean ok, String message, String oldValue, String applied) {
            this.ok = ok;
            this.message = message;
            this.oldValue = oldValue;
            this.applied = applied;
        }
    }

    static final Backend DEFAULT_BACKEND = new Backend() {
        @Override
        public String read(String path) {
            return Sysfs.read(path);
        }

        @Override
        public boolean write(String path, String value) {
            return Sysfs.write(path, value);
        }
    };

    static Backend backend = DEFAULT_BACKEND;

    private SafeConfig() {
    }

    /** Test hook: inject an in-memory backend. */
    public static void setBackend(Backend b) {
        backend = b == null ? DEFAULT_BACKEND : b;
    }

    public static Outcome apply(String label, String path, String value, Validator validator) {
        String old = backend.read(path);
        if (old == null) {
            return fail(label, path, "", value, "Interface not readable");
        }
        if (value == null) {
            return fail(label, path, old, "", "Empty value");
        }
        String val = value.trim();
        if (!ValueCheck.safeValue(val)) {
            return fail(label, path, old, val, "Unsafe value rejected");
        }
        if (validator != null) {
            String reason = validator.validate(val);
            if (reason != null) {
                return fail(label, path, old, val, reason);
            }
        }
        if (!Sysfs.writablePath(path)) {
            return fail(label, path, old, val, "Read-only interface");
        }
        if (!backend.write(path, val)) {
            return fail(label, path, old, val, "Write failed");
        }
        String now = backend.read(path);
        if (now == null || !ValueCheck.sameValue(val, now)) {
            boolean rolledBack = backend.write(path, old);
            String back = backend.read(path);
            boolean restored = back != null && ValueCheck.sameValue(old, back);
            String msg = "Verification failed, " + (rolledBack && restored ? "rolled back" : "rollback unverified");
            record(new ChangeLog.Record(label, path, old, val, false, msg));
            return new Outcome(false, msg, old, val);
        }
        record(new ChangeLog.Record(label, path, old, now, true, "Verified"));
        Profiles.rememberOriginal(path, old);
        return new Outcome(true, "Applied and verified", old, now);
    }

    private static Outcome fail(String label, String path, String old, String value, String msg) {
        record(new ChangeLog.Record(label, path, old, value, false, msg));
        return new Outcome(false, msg, old, value);
    }

    private static void record(ChangeLog.Record r) {
        ChangeLog log = ChangeLog.get();
        if (log != null) {
            log.add(r);
        }
    }
}
