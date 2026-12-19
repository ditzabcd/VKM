package com.ditz.vkm.sysfs;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Direct, unprivileged node access. Most /sys and /proc entries are world
 * readable, so monitoring never needs a root shell.
 */
public final class FileNodeAccess implements NodeAccess {

    @Override
    public boolean exists(String path) {
        File file = new File(path);
        return file.exists() && file.isFile();
    }

    @Override
    public String read(String path) {
        File file = new File(path);
        if (!file.isFile() || !file.canRead()) {
            return null;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            return line == null ? null : line.trim();
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    @Override
    public boolean write(String path, String value) {
        return false;
    }
}
