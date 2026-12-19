package com.ditz.vkm.engine;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Validated, verified, rollback-capable writer for kernel nodes. Pure Java.
 *
 * <p>Every write follows the same order: existence check, rule validation,
 * current value read, previous value backup, write, read-back verification.
 * Any failure rolls back every node this batch already changed.</p>
 */
public final class ApplyEngine {

    /** Persistence hook for the previous value of a node. */
    public interface Backup {
        String get(String path);

        void put(String path, String value);
    }

    public static final class Change {
        public final NodeSpec spec;
        public final String value;

        public Change(NodeSpec spec, String value) {
            this.spec = spec;
            this.value = value;
        }
    }

    public static final class Item {
        public final Change change;
        public String previous;
        public String result;
        public String error;
        public boolean success;
        public boolean rolledBack;

        Item(Change change) {
            this.change = change;
        }

        public String label() {
            return change.spec.label;
        }
    }

    public static final class Report {
        public final List<Item> items;
        public final List<Item> rollbacks;

        Report(List<Item> items, List<Item> rollbacks) {
            this.items = Collections.unmodifiableList(items);
            this.rollbacks = Collections.unmodifiableList(rollbacks);
        }

        public boolean success() {
            for (Item item : items) {
                if (!item.success) {
                    return false;
                }
            }
            return !items.isEmpty();
        }

        public int failed() {
            int count = 0;
            for (Item item : items) {
                if (!item.success) {
                    count++;
                }
            }
            return count;
        }

        public String summary() {
            if (items.isEmpty()) {
                return "Nothing to apply.";
            }
            StringBuilder sb = new StringBuilder();
            for (Item item : items) {
                sb.append(item.success ? "OK   " : "FAIL ")
                        .append(item.label());
                if (item.success) {
                    sb.append(" = ").append(item.result);
                } else if (item.error != null) {
                    sb.append(": ").append(item.error);
                }
                if (item.rolledBack) {
                    sb.append(" (rolled back)");
                }
                sb.append('\n');
            }
            return sb.toString().trim();
        }
    }

    private ApplyEngine() {
    }

    public static Report apply(NodeAccess access, Backup backup, List<Change> changes) {
        List<Item> items = new ArrayList<>();
        List<Item> rollbacks = new ArrayList<>();
        if (changes == null || changes.isEmpty()) {
            return new Report(items, rollbacks);
        }

        boolean abort = false;
        for (Change change : changes) {
            Item item = new Item(change);
            items.add(item);
            if (abort) {
                item.error = "skipped after earlier failure";
                continue;
            }
            if (access == null) {
                item.error = "no node access";
                abort = true;
                continue;
            }
            NodeSpec spec = change.spec;
            String target = change.value == null ? null : change.value.trim();

            String validationError = spec.validate(target);
            if (validationError != null) {
                item.error = validationError;
                abort = true;
                continue;
            }
            if (!access.exists(spec.path)) {
                item.error = "node not present";
                abort = true;
                continue;
            }
            String previous = access.read(spec.path);
            if (previous == null) {
                item.error = "cannot read current value";
                abort = true;
                continue;
            }
            item.previous = previous;
            if (previous.equals(target)) {
                item.success = true;
                item.result = previous;
                continue;
            }
            if (backup != null) {
                backup.put(spec.path, previous);
            }
            if (!access.write(spec.path, target)) {
                item.error = "write rejected by kernel";
                abort = true;
                continue;
            }
            String verify = access.read(spec.path);
            if (verify != null && verify.equals(target)) {
                item.success = true;
                item.result = verify;
            } else {
                item.error = verify == null
                        ? "value could not be read back"
                        : "kernel kept " + verify;
                abort = true;
            }
        }

        if (abort) {
            rollback(access, items, rollbacks);
        }
        return new Report(items, rollbacks);
    }

    private static void rollback(NodeAccess access, List<Item> items, List<Item> rollbacks) {
        for (int i = items.size() - 1; i >= 0; i--) {
            Item item = items.get(i);
            if (!item.success || item.previous == null) {
                continue;
            }
            boolean restored = false;
            if (NodeSpec.isSafePath(item.change.spec.path)
                    && NodeSpec.isSafeValue(item.previous)) {
                restored = access.write(item.change.spec.path, item.previous);
            }
            item.success = false;
            item.rolledBack = true;
            item.error = (item.error == null ? "rolled back" : item.error + "; rolled back")
                    + (restored ? "" : " (restore failed)");
            rollbacks.add(item);
        }
    }
}
