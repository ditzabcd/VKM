package com.ditz.vkm.device;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class ThermalManagerTest {

    @Test
    public void toCelsiusRejectsMissingAndGarbage() {
        assertTrue(Double.isNaN(ThermalManager.toCelsius(null)));
        assertTrue(Double.isNaN(ThermalManager.toCelsius("")));
        assertTrue(Double.isNaN(ThermalManager.toCelsius("n/a")));
    }

    @Test
    public void toCelsiusScalesMillidegrees() {
        assertEquals(41.5, ThermalManager.toCelsius("41500"), 0.001);
        assertEquals(41.5, ThermalManager.toCelsius(" 41.5 \n"), 0.001);
    }
}
