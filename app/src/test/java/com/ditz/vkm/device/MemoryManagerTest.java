package com.ditz.vkm.device;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import com.ditz.vkm.sysfs.NodeAccess;

import org.junit.Test;

public final class MemoryManagerTest {

    /** A device without zram exposes none of the /sys/block/zram0 nodes. */
    private static final class MissingNodes implements NodeAccess {
        @Override
        public boolean exists(String path) {
            return false;
        }

        @Override
        public String read(String path) {
            return null;
        }

        @Override
        public boolean write(String path, String value) {
            return false;
        }
    }

    @Test
    public void readSurvivesMissingZramNodes() {
        MemoryManager.Snapshot snapshot = MemoryManager.read(new MissingNodes());
        assertNotNull(snapshot);
        assertEquals(0, snapshot.zramDisksizeBytes);
        assertEquals(0, snapshot.zramUsedBytes);
        assertEquals("", snapshot.zramAlgorithm);
        assertEquals("", snapshot.zramState);
    }

    @Test
    public void specsSkipNodesThatDoNotExist() {
        assertEquals(0, MemoryManager.specs(new MissingNodes()).size());
    }
}
