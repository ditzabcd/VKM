package com.ditz.vkm.sysfs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ditz.vkm.root.RootResult;
import com.ditz.vkm.root.RootShell;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Monitoring must never pay for a root shell just to stat or miss a node. */
public final class RootNodeAccessTest {

    private static final class RecordingShell implements RootShell {
        final List<String> commands = new ArrayList<>();
        String stdout = "";

        @Override
        public RootResult exec(String command, long timeoutMs) {
            commands.add(command);
            return new RootResult(stdout, "", 0, false);
        }
    }

    @Test
    public void existsDoesNotSpawnSu() {
        RecordingShell shell = new RecordingShell();
        RootNodeAccess access = new RootNodeAccess(shell);

        assertTrue(access.exists("/proc/sys/kernel/osrelease"));
        assertFalse(access.exists("/sys/vkm/definitely-missing"));
        assertFalse(access.exists("/etc/passwd"));
        assertEquals(0, shell.commands.size());
    }

    @Test
    public void readableNodeSkipsTheShell() {
        RecordingShell shell = new RecordingShell();
        RootNodeAccess access = new RootNodeAccess(shell);

        String value = access.read("/proc/stat");
        assertTrue(value != null && !value.isEmpty());
        assertEquals(0, shell.commands.size());
    }

    @Test
    public void missingNodeIsNotCostly() {
        RecordingShell shell = new RecordingShell();
        RootNodeAccess access = new RootNodeAccess(shell);

        assertNull(access.read("/sys/vkm/definitely-missing"));
        assertEquals(0, shell.commands.size());
    }

    @Test
    public void writesStillUseTheRootShell() {
        RecordingShell shell = new RecordingShell();
        RootNodeAccess access = new RootNodeAccess(shell);

        assertTrue(access.write("/sys/devices/system/cpu/cpufreq/policy0/scaling_governor", "performance"));
        assertEquals(1, shell.commands.size());
        assertTrue(shell.commands.get(0).startsWith("printf '%s' 'performance' >"));
    }
}
