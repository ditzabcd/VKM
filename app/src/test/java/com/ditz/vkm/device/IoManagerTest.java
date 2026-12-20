package com.ditz.vkm.device;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class IoManagerTest {

    @Test
    public void currentSchedulerReadsBracketedToken() {
        assertEquals("mq-deadline", IoManager.currentScheduler("[mq-deadline] none"));
        assertEquals("none", IoManager.currentScheduler("mq-deadline [none]"));
        assertEquals("cfq", IoManager.currentScheduler("cfq"));
        assertEquals("", IoManager.currentScheduler(null));
    }
}
