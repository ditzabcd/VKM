package com.ditz.vkm.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CommandRunnerTest {
    @Test
    public void capturesExitCodeStdoutAndStderr() {
        Result ok = CommandRunner.exec(new String[]{"/bin/sh", "-c", "printf hello; printf err >&2; exit 3"}, 5);
        assertEquals("hello", ok.out);
        assertEquals("err", ok.err);
        assertEquals(3, ok.code);
        assertFalse(ok.ok());
        assertFalse(ok.timedOut);
    }

    @Test
    public void timesOutAndKillsLongCommand() {
        long start = System.currentTimeMillis();
        Result r = CommandRunner.exec(new String[]{"/bin/sh", "-c", "sleep 5"}, 1);
        long elapsed = System.currentTimeMillis() - start;
        assertTrue(r.timedOut);
        assertFalse(r.ok());
        assertTrue("timeout took too long: " + elapsed, elapsed < 4000);
    }

    @Test
    public void truncatedOutputCannotReportSuccess() {
        Result r = CommandRunner.exec(new String[]{"/bin/sh", "-c", "printf 123456789"}, 5, 4);
        assertEquals("1234", r.out);
        assertEquals(0, r.code);
        assertTrue(r.incomplete);
        assertFalse(r.ok());
    }
}
