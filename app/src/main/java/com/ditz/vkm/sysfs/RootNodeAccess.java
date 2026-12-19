package com.ditz.vkm.sysfs;

import com.ditz.vkm.root.RootManager;
import com.ditz.vkm.root.RootResult;
import com.ditz.vkm.root.RootShell;

/**
 * Root backed access. Reads fall back to the unprivileged reader first, so
 * normal monitoring stays off the root shell.
 */
public final class RootNodeAccess implements NodeAccess {

    private final RootShell shell;
    private final FileNodeAccess fileAccess = new FileNodeAccess();

    public RootNodeAccess() {
        this(RootManager.get().shell());
    }

    public RootNodeAccess(RootShell shell) {
        this.shell = shell;
    }

    @Override
    public boolean exists(String path) {
        if (!NodeSpec.isSafePath(path)) {
            return false;
        }
        if (fileAccess.exists(path)) {
            return true;
        }
        RootResult result = shell.exec("test -e '" + path + "' && echo 1", 4000);
        return "1".equals(result.text());
    }

    @Override
    public String read(String path) {
        String direct = fileAccess.read(path);
        if (direct != null) {
            return direct;
        }
        if (!NodeSpec.isSafePath(path)) {
            return null;
        }
        RootResult result = shell.exec("cat '" + path + "' 2>/dev/null", 4000);
        String text = result.text();
        return text.isEmpty() ? null : text;
    }

    @Override
    public boolean write(String path, String value) {
        if (!NodeSpec.isSafePath(path) || !NodeSpec.isSafeValue(value)) {
            return false;
        }
        String command = "printf '%s' '" + value + "' > '" + path + "'";
        RootResult result = shell.exec(command, 6000);
        return result.ok();
    }
}
