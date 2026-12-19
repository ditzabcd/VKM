package com.ditz.vkm.profiles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

public final class ProfileTest {

    @Test
    public void roundTripsThroughJson() throws Exception {
        Profile profile = new Profile("Daily");
        profile.values.put("/proc/sys/vm/swappiness", "100");
        profile.values.put("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor", "schedutil");
        Profile restored = Profile.fromJson(new JSONObject(profile.toJson().toString()));
        assertEquals("Daily", restored.name);
        assertEquals(profile.values, restored.values);
    }

    @Test
    public void rejectsPathTraversal() {
        JSONObject json = new JSONObject();
        try {
            json.put("name", "evil");
            JSONObject values = new JSONObject();
            values.put("/sys/../../data/local/tmp/x", "1");
            json.put("values", values);
            Profile.fromJson(json);
            fail("expected rejection");
        } catch (JSONException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    @Test
    public void rejectsCommandInjectionValue() {
        JSONObject json = new JSONObject();
        try {
            json.put("name", "evil");
            JSONObject values = new JSONObject();
            values.put("/proc/sys/vm/swappiness", "1; reboot");
            json.put("values", values);
            Profile.fromJson(json);
            fail("expected rejection");
        } catch (JSONException expected) {
            assertTrue(expected.getMessage().contains("rejected value"));
        }
    }

    @Test
    public void validatesNames() {
        assertNull(Profile.validateName("Balanced"));
        assertNotNull(Profile.validateName(""));
        assertNotNull(Profile.validateName(null));
        assertNotNull(Profile.validateName("bad/name"));
        assertNotNull(Profile.validateName(new String(new char[60]).replace('\0', 'a')));
    }

    @Test
    public void rejectsTooManyValues() {
        JSONObject json = new JSONObject();
        try {
            json.put("name", "huge");
            JSONObject values = new JSONObject();
            for (int i = 0; i < Profile.MAX_VALUES + 1; i++) {
                values.put("/proc/sys/vm/node" + i, "1");
            }
            json.put("values", values);
            Profile.fromJson(json);
            fail("expected rejection");
        } catch (JSONException expected) {
            assertTrue(expected.getMessage().contains("too many"));
        }
    }

    @Test
    public void requiresValuesObject() {
        JSONObject json = new JSONObject();
        try {
            json.put("name", "empty");
            Profile.fromJson(json);
            fail("expected rejection");
        } catch (JSONException expected) {
            assertTrue(expected.getMessage().contains("no values"));
        }
    }
}
