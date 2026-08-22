package com.kismetheory.astrawake

import org.junit.Assert.assertEquals
import org.junit.Test

class AstraPreferencesTest {
    @Test
    fun defaultSensitivityIsValidPorcupineSensitivity() {
        assertEquals(0.5f, AstraPreferences.DEFAULT_SENSITIVITY)
    }
}
