package com.ditz.vkm.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SafeConfig {
    public interface Backend {
        String read(String path);
        boolean write(String path, String value);
        boolean canWrite(String path);
    }

    public interface Validator {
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

    public static final Backend DEFAULT_BACKEND = new Backend() {
        public String read(String path) { return Sysfs.read(path); }
        public boolean write(String path, String value) { return Sysfs.write(path, value); }
        public boolean canWrite(String path) { return Sysfs.canWrite(path); }
    };
    private static Backend backend = DEFAULT_BACKEND;

    private SafeConfig() { }

    static synchronized void setBackend(Backend b) {
        backend = b == null ? DEFAULT_BACKEND : b;
    }

    public static synchronized String rejection(String path, String value) {
        try {
            String reason = ControlPolicy.validate(path, value, backend, Collections.emptyMap());
            return reason != null ? reason : backend.canWrite(path) ? null : "Root required or interface read-only";
        } catch (RuntimeException e) {
            return "Interface check failed";
        }
    }

    static synchronized String currentValue(String path) {
        return ValueCheck.selectedValue(backend.read(path));
    }

    public static synchronized Outcome apply(String label, String path, String value, Validator validator) {
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put(path, value);
        return applyAll(label, values, validator);
    }

    public static synchronized Outcome applyAll(String label, Map<String, String> values) {
        return applyAll(label, values, null);
    }

    private static Outcome applyAll(String label, Map<String, String> input, Validator validator) {
        LinkedHashMap<String, String> old = new LinkedHashMap<>();
        List<String> attempted = new ArrayList<>();
        String path = "";
        String requested = "";
        try {
            ProfileCodec.validateValues(input);
            LinkedHashMap<String, String> target = new LinkedHashMap<>(input);
            if (target.isEmpty()) {
                throw new IllegalArgumentException("No values to apply");
            }
            for (Map.Entry<String, String> entry : target.entrySet()) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new IllegalStateException("Cancelled before write");
                }
                path = entry.getKey();
                requested = entry.getValue();
                String reason = ControlPolicy.validate(path, requested, backend, target);
                if (reason == null && validator != null) {
                    reason = validator.validate(requested);
                }
                if (reason != null) {
                    throw new IllegalArgumentException(path + ": " + reason);
                }
                if (!backend.canWrite(path)) {
                    throw new IllegalStateException(path + ": Root required or interface read-only");
                }
                String current = ValueCheck.selectedValue(backend.read(path));
                if (current == null) {
                    throw new IllegalStateException(path + ": No restorable current value");
                }
                reason = ControlPolicy.validate(path, current, backend, Collections.emptyMap());
                if (reason != null) {
                    throw new IllegalStateException(path + ": Current value cannot be safely restored");
                }
                old.put(path, current);
            }

            // Plan min/max transitions against simulated current values, not just the final pair.
            LinkedHashMap<String, String> state = new LinkedHashMap<>(old);
            List<String> order = new ArrayList<>();
            while (order.size() < target.size()) {
                boolean progress = false;
                for (String candidate : target.keySet()) {
                    if (!order.contains(candidate)
                            && ControlPolicy.validate(candidate, target.get(candidate), backend, state) == null) {
                        order.add(candidate);
                        state.put(candidate, target.get(candidate));
                        progress = true;
                    }
                }
                if (!progress) {
                    throw new IllegalArgumentException("No valid control transition order");
                }
            }
            Profiles.rememberOriginals(old);
            for (String candidate : order) {
                path = candidate;
                requested = target.get(path);
                if (Thread.currentThread().isInterrupted()) {
                    throw new IllegalStateException("Cancelled before write");
                }
                String reason = rejection(path, requested);
                if (reason != null || !ValueCheck.sameValue(old.get(path), backend.read(path))) {
                    throw new IllegalStateException(path + ": Interface changed since validation");
                }
                if (ValueCheck.sameValue(old.get(path), requested)) {
                    continue;
                }
                attempted.add(path);
                if (!backend.write(path, requested) || !ValueCheck.sameValue(requested, backend.read(path))) {
                    throw new IllegalStateException(path + ": Write or read-back failed");
                }
                record(label, path, old.get(path), requested, true, "Read-back verified");
            }
            return new Outcome(true, target.size() + " value(s) verified", old.get(path), requested);
        } catch (RuntimeException e) {
            // Cancellation must not prevent bounded recovery of writes already attempted.
            boolean interrupted = Thread.interrupted();
            boolean restored = true;
            try {
                Collections.reverse(attempted);
                for (String changed : attempted) {
                    boolean verified = false;
                    try {
                        interrupted |= Thread.interrupted();
                        if (backend.canWrite(changed)
                                && ControlPolicy.validate(changed, old.get(changed), backend, Collections.emptyMap()) == null) {
                            backend.write(changed, old.get(changed));
                            verified = ValueCheck.sameValue(old.get(changed), backend.read(changed));
                        }
                    } catch (RuntimeException ignored) {
                        verified = false;
                    }
                    restored &= verified;
                    record(label, changed, input.get(changed), old.get(changed), verified,
                            verified ? "Rollback verified" : "ROLLBACK UNVERIFIED");
                }
            } finally {
                interrupted |= Thread.interrupted();
                if (interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
            String message = (e.getMessage() == null ? "Configuration failed" : e.getMessage())
                    + (attempted.isEmpty() ? "; no writes attempted" : restored ? "; rolled back" : "; ROLLBACK UNVERIFIED");
            record(label, path, old.get(path), requested, false, message);
            return new Outcome(false, message, old.get(path), requested);
        }
    }

    private static void record(String label, String path, String old, String value, boolean ok, String message) {
        try {
            ChangeLog log = ChangeLog.get();
            if (log != null) {
                log.add(new ChangeLog.Record(label, path, old, value, ok, message));
            }
        } catch (RuntimeException ignored) {
            // History failure must not interrupt rollback.
        }
    }
}
