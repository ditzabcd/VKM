package com.ditz.vkm.core;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;

class TestIo implements SafeConfig.Backend {
    static final String SWAP = "/proc/sys/vm/swappiness";
    static final String DIRTY = "/proc/sys/vm/dirty_ratio";
    static final String CPU = "/sys/devices/system/cpu/cpufreq/policy0/";
    final LinkedHashMap<String, String> values = new LinkedHashMap<>();
    final List<String> writes = new ArrayList<>();

    TestIo() {
        values.put(SWAP, "45");
        values.put(DIRTY, "15");
        values.put(CPU + "scaling_available_frequencies", "500 1000 1500 2000");
        values.put(CPU + "cpuinfo_min_freq", "500");
        values.put(CPU + "cpuinfo_max_freq", "2000");
        values.put(CPU + "scaling_min_freq", "500");
        values.put(CPU + "scaling_max_freq", "1000");
    }

    public String read(String path) { return values.get(path); }
    public boolean canWrite(String path) { return values.containsKey(path); }
    public boolean write(String path, String value) {
        writes.add(path + "=" + value);
        values.put(path, value);
        return true;
    }
}
