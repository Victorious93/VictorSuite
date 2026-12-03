package com.termux.victor.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTokenTest {
    @Test
    fun existingOrNewKeepsAPresentTokenAndCreatesOtherwise() {
        assertEquals("abc", WidgetToken.existingOrNew("abc"))
        val created = WidgetToken.existingOrNew(null)
        assertTrue(created.isNotEmpty())
        assertNotEquals(created, WidgetToken.existingOrNew(null))
        assertTrue(WidgetToken.existingOrNew("").isNotEmpty())
    }

    @Test
    fun matchesRequiresANonEmptyStoredToken() {
        assertTrue(WidgetToken.matches("secret", "secret"))
        assertFalse(WidgetToken.matches("secret", "other"))
        assertFalse(WidgetToken.matches(null, "secret"))
        assertFalse(WidgetToken.matches("", ""))
        assertFalse(WidgetToken.matches("secret", null))
    }

    @Test
    fun extraAndPrefsAreOwnedByVictorSuiteNotTheStandalonePackage() {
        assertEquals("victor_widget_prefs", WidgetToken.PREFS_NAME)
        assertEquals("com.termux.victor.widget.EXTRA_TOKEN", WidgetToken.EXTRA_TOKEN)
        assertFalse(WidgetToken.PREFS_NAME.contains("com.termux.widget"))
        assertFalse(WidgetToken.EXTRA_TOKEN.contains("com.termux.widget."))
    }
}
