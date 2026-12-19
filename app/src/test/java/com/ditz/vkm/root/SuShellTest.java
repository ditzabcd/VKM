package com.ditz.vkm.root;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Exercises the real process plumbing against the local POSIX shell. */
public final class SuShellTest {

    @Test
    public void capturesStdoutAndExitCode() {
        SuShell shell = new SuShell("sh");
        RootResult result = shell.exec("echo ok", 4000);
        assertTrue(result.ok());
        assertEquals("ok", result.text());
        assertEquals(0, result.exitCode);
    }

    @Test
    public void capturesStderrAndExitCode() {
        SuShell shell = new SuShell("sh");
        RootResult result = shell.exec("echo bad >&2; exit 7", 4000);
        assertFalse(result.ok());
        assertEquals(7, result.exitCode);
        assertTrue(result.stderr.contains("bad"));
    }

    @Test
    public void timesOutAndKillsProcess() {
        SuShell shell = new SuShell("sh");
        long start = System.currentTimeMillis();
        RootResult result = shell.exec("sleep 5", 400);
        long elapsed = System.currentTimeMillis() - start;
        assertTrue(result.timedOut);
        assertTrue("should return promptly", elapsed < 3000);
    }

    @Test
    public void reportsMissingBinary() {
        SuShell shell = new SuShell("/nonexistent/su");
        RootResult result = shell.exec("id", 1000);
        assertFalse(result.ok());
        assertFalse(result.timedOut);
        assertTrue(result.stderr.contains("cannot start su"));
    }
}
