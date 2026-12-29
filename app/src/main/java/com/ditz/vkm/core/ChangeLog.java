package com.ditz.vkm.core;

import org.json.JSONObject;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Persistent history of applied configuration changes. */
public final class ChangeLog {
    public static final class Record {
        public final long time;
        public final String label;
        public final String path;
        public final String oldValue;
        public final String newValue;
        public final boolean ok;
        public final String message;

        public Record(String label, String path, String oldValue, String newValue, boolean ok, String message) {
            this(System.currentTimeMillis(), label, path, oldValue, newValue, ok, message);
        }

        Record(long time, String label, String path, String oldValue, String newValue, boolean ok, String message) {
            this.time = time;
            this.label = label == null ? "" : label;
            this.path = path == null ? "" : path;
            this.oldValue = oldValue == null ? "" : oldValue;
            this.newValue = newValue == null ? "" : newValue;
            this.ok = ok;
            this.message = message == null ? "" : message;
        }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("time", time);
                o.put("label", label);
                o.put("path", path);
                o.put("old", oldValue);
                o.put("new", newValue);
                o.put("ok", ok);
                o.put("msg", message);
            } catch (Exception ignored) {
            }
            return o;
        }

        static Record fromJson(String line) {
            try {
                JSONObject o = new JSONObject(line);
                return new Record(o.optLong("time", System.currentTimeMillis()), o.optString("label"),
                        o.optString("path"), o.optString("old"), o.optString("new"), o.optBoolean("ok"),
                        o.optString("msg"));
            } catch (Exception e) {
                return null;
            }
        }
    }

    private static final int MAX = 200;
    private static ChangeLog instance;
    private final File file;
    private final ArrayDeque<Record> records = new ArrayDeque<>();

    private ChangeLog(File file) {
        this.file = file;
        load();
    }

    public static synchronized void init(File file) {
        instance = new ChangeLog(file);
    }

    public static ChangeLog get() {
        return instance;
    }

    public synchronized void add(Record r) {
        records.addFirst(r);
        while (records.size() > MAX) {
            records.removeLast();
        }
        persist();
    }

    public synchronized List<Record> recent(int limit) {
        List<Record> list = new ArrayList<>();
        for (Record r : records) {
            if (list.size() >= limit) {
                break;
            }
            list.add(r);
        }
        return list;
    }

    public synchronized void clear() {
        Profiles.writeText(file, "");
        records.clear();
    }

    private void load() {
        if (file == null || !file.exists()) {
            return;
        }
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            long offset = Math.max(0, in.length() - 1024 * 1024);
            in.seek(offset);
            if (offset > 0) {
                in.readLine();
            }
            byte[] tail = new byte[(int) (in.length() - in.getFilePointer())];
            in.readFully(tail);
            for (String line : new String(tail, StandardCharsets.UTF_8).split("\n")) {
                Record r = Record.fromJson(line);
                if (r != null) {
                    records.addFirst(r);
                    if (records.size() > MAX) {
                        records.removeLast();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void persist() {
        StringBuilder text = new StringBuilder();
        java.util.Iterator<Record> it = records.descendingIterator();
        while (it.hasNext()) {
            text.append(it.next().toJson()).append('\n');
        }
        try {
            Profiles.writeText(file, text.toString());
        } catch (RuntimeException ignored) {
            // Failed history persistence must not interrupt configuration rollback.
        }
    }
}
