package com.ditz.vkm.core;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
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
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.write((r.toJson().toString() + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // history stays in memory even when disk write fails
        }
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
        records.clear();
        try (FileOutputStream out = new FileOutputStream(file, false)) {
            out.write(new byte[0]);
        } catch (Exception ignored) {
        }
    }

    private void load() {
        if (file == null || !file.exists()) {
            return;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            List<Record> tmp = new ArrayList<>();
            while ((line = br.readLine()) != null) {
                Record r = Record.fromJson(line);
                if (r != null) {
                    tmp.add(r);
                }
            }
            for (int i = tmp.size() - 1; i >= 0; i--) {
                records.addLast(tmp.get(i));
            }
        } catch (Exception ignored) {
        }
    }
}
