package com.ditz.vkm.tuning

import com.ditz.vkm.data.model.ApplyResult
import com.ditz.vkm.data.model.TuningPersistencePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TuningPersistencePolicyTest {
    @Test fun persistsOnlyVerifiedOrAdjustedStateAfterSuccessfulRefresh() {
        assertTrue(TuningPersistencePolicy.shouldPersist(ApplyResult.Applied("a", "a"), true, true))
        assertTrue(TuningPersistencePolicy.shouldPersist(ApplyResult.Adjusted("a", "b", "clamped"), true, true))
        assertFalse(TuningPersistencePolicy.shouldPersist(ApplyResult.Failed("write failed"), true, true))
        assertFalse(TuningPersistencePolicy.shouldPersist(ApplyResult.Applied("a", "a"), false, true))
        assertFalse(TuningPersistencePolicy.shouldPersist(ApplyResult.Applied("a", "a"), true, false))
    }
}
