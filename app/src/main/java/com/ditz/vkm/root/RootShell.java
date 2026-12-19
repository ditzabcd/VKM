package com.ditz.vkm.root;

/**
 * Abstraction over a root command provider. VKM never keeps a long lived root
 * process: every call spawns, completes and exits.
 */
public interface RootShell {

    /** Runs a shell command as root. Blocks until completion or timeout. */
    RootResult exec(String command, long timeoutMs);
}
