package com.ditz.vkm.sysfs;

/** Narrow read/write contract around kernel nodes; mocked in unit tests. */
public interface NodeAccess {

    boolean exists(String path);

    /** @return trimmed content or null when unreadable. */
    String read(String path);

    /** Writes an already validated value. @return true only when the write exited 0. */
    boolean write(String path, String value);
}
