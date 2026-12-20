package com.ditz.vkm.sysfs;

import com.ditz.vkm.root.RootManager;
import com.ditz.vkm.root.RootResult;
import com.ditz.vkm.root.RootShell;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Root backed access. Reads fall back to the unprivileged reader first, so
 * normal monitoring stays off the root shell.
 *
 * <p>Monitoring ticks must never spawn {@code su}: a root shell costs tens to
 * hundreds of milliseconds and KernelSU may ask for the grant again, which is
 * what made the UI stutter every refresh. Existence checks use plain stat, and
 * a root read is only attempted for a node that exists but cannot be read by
 * this process, cached for a few seconds so repeated ticks reuse the answer.</p>
 */
public final class RootNodeAccess implements NodeAccess {

    private static final long ROOT_READ_CACHE_MS = 4000L;
    private static final int ROOT_READ_CACHE_MAX = 64;

    private final RootShell shell;
    private final FileNodeAccess fileAccess = new FileNodeAccess();
    private final Map<String, Cached> rootReads = new ConcurrentHashMap<>();

    public RootNodeAccess() {
        this(RootManager.get().shell());
    }

    public RootNodeAccess(RootShell shell) {
        this.shell = shell;
    }

    private static final class Cached {
        final String value;
        final long stamp;

        Cached(String value, long stamp) {
            this.value = value;
            this.stamp = stamp;
        }
    }

    @Override
    public boolean exists(String path) {
        // stat needs no privilege for /sys and /proc/sys; a root `test -e` per
        // probe was the second half of the monitoring stall.
        return NodeSpec.isSafePath(path) && new File(path).exists();
    }

    @Override
    public String read(String path) {
        String direct = fileAccess.read(path);
        if (direct != null || !NodeSpec.isSafePath(path)) {
            return direct;
        }
        if (!new File(path).exists()) {
            return null;
        }
        long now = System.currentTimeMillis();
        Cached cached = rootReads.get(path);
        if (cached != null && now - cached.stamp < ROOT_READ_CACHE_MS) {
            return cached.value;
        }
        RootResult result = shell.exec("cat '" + path + "' 2>/dev/null", 4000);
        String text = result.text();
        String value = text.isEmpty() ? null : text;
        if (rootReads.size() >= ROOT_READ_CACHE_MAX) {
            rootReads.clear();
        }
        rootReads.put(path, new Cached(value, now));
        return value;
    }

    @Override
    public boolean write(String path, String value) {
        if (!NodeSpec.isSafePath(path) || !NodeSpec.isSafeValue(value)) {
            return false;
        }
        String command = "printf '%s' '" + value + "' > '" + path + "'";
        RootResult result = shell.exec(command, 6000);
        if (result.ok()) {
            rootReads.remove(path);
        }
        return result.ok();
    }
}
