package com.ditz.vkm.root;

/**
 * Root access gateway. Detection is cached in memory for the app process
 * lifetime; the root shell itself is spawned per command, never held open.
 */
public final class RootManager {

    public static final long DEFAULT_TIMEOUT_MS = 8000L;

    private static volatile RootManager instance;

    private final RootShell shell;
    private volatile RootProvider provider;
    private volatile boolean available;
    private volatile String providerVersion = "";
    private volatile String lastError = "";

    private RootManager(RootShell shell) {
        this.shell = shell;
    }

    public static RootManager get() {
        RootManager local = instance;
        if (local == null) {
            synchronized (RootManager.class) {
                local = instance;
                if (local == null) {
                    local = new RootManager(new SuShell());
                    instance = local;
                }
            }
        }
        return local;
    }

    /** Test hook: replaces the singleton with a custom shell. */
    public static void installForTest(RootShell custom) {
        synchronized (RootManager.class) {
            instance = new RootManager(custom);
        }
    }

    public RootShell shell() {
        return shell;
    }

    public boolean isAvailable() {
        if (provider == null) {
            detect();
        }
        return available;
    }

    public RootProvider provider() {
        if (provider == null) {
            detect();
        }
        return provider;
    }

    public String providerVersion() {
        if (provider == null) {
            detect();
        }
        return providerVersion;
    }

    public String lastError() {
        return lastError;
    }

    /** Runs a probe once; safe to call from any thread and repeatedly. */
    public synchronized void detect() {
        if (provider != null) {
            return;
        }
        try {
            RootResult result = shell.exec(
                    "id -u; ls -d /data/adb/ksu /data/adb/magisk /data/adb/ap 2>/dev/null",
                    DEFAULT_TIMEOUT_MS);
            String out = result.text();
            if (!result.ok() || out.isEmpty()) {
                provider = RootProvider.NONE;
                available = false;
                lastError = result.timedOut ? "root prompt timed out"
                        : (result.stderr.trim().isEmpty() ? "su returned no root shell"
                        : result.stderr.trim());
                return;
            }
            String[] lines = out.split("\n");
            boolean rootUid = false;
            boolean hasKsu = false;
            boolean hasMagisk = false;
            boolean hasAp = false;
            for (String raw : lines) {
                String line = raw.trim();
                if (line.equals("0")) {
                    rootUid = true;
                } else if (line.contains("/data/adb/ksu")) {
                    hasKsu = true;
                } else if (line.contains("/data/adb/magisk")) {
                    hasMagisk = true;
                } else if (line.contains("/data/adb/ap")) {
                    hasAp = true;
                }
            }
            available = rootUid;
            if (!rootUid) {
                provider = RootProvider.NONE;
                lastError = "su executed but uid is not 0 (denied?)";
                return;
            }
            lastError = "";
            if (hasKsu) {
                providerVersion = probeKsuVersion();
                provider = providerVersion.toLowerCase().contains("next")
                        ? RootProvider.KERNELSU_NEXT : RootProvider.KERNELSU;
            } else if (hasMagisk) {
                provider = RootProvider.MAGISK;
                providerVersion = "";
            } else if (hasAp) {
                provider = RootProvider.APATCH;
                providerVersion = "";
            } else {
                provider = RootProvider.UNKNOWN;
            }
        }
    }

    private String probeKsuVersion() {
        RootResult result = shell.exec("ksud -V 2>/dev/null || ksud -v 2>/dev/null", 4000);
        String text = result.text();
        return text.length() > 120 ? text.substring(0, 120) : text;
    }

    /** Convenience: executes with the default timeout. */
    public RootResult exec(String command) {
        return shell.exec(command, DEFAULT_TIMEOUT_MS);
    }
}
