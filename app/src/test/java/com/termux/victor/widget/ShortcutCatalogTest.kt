package com.termux.victor.widget

import com.termux.shared.termux.TermuxConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutCatalogTest {
    private val shortcuts = TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR_PATH
    private val tasks = TermuxConstants.TERMUX_SHORTCUT_TASKS_SCRIPTS_DIR_PATH
    private val icons = TermuxConstants.TERMUX_SHORTCUT_SCRIPT_ICONS_DIR_PATH
    private val dataHome = TermuxConstants.TERMUX_DATA_HOME_DIR_PATH
    private val home = TermuxConstants.TERMUX_HOME_DIR_PATH

    @Test
    fun allowsScriptsUnderShortcutsOrDataHomeOnly() {
        assertTrue(ShortcutCatalog.isAllowedScriptPath("$shortcuts/hello"))
        assertTrue(ShortcutCatalog.isAllowedScriptPath("$tasks/job"))
        assertTrue(ShortcutCatalog.isAllowedScriptPath("$dataHome/script"))
        assertFalse(ShortcutCatalog.isAllowedScriptPath(shortcuts))
        assertFalse(ShortcutCatalog.isAllowedScriptPath(dataHome))
        assertFalse(ShortcutCatalog.isAllowedScriptPath("$home/.bashrc"))
        assertFalse(ShortcutCatalog.isAllowedScriptPath("/tmp/hello"))
        assertFalse(ShortcutCatalog.isAllowedScriptPath("/data/data/com.termux/files/usr/bin/id"))
    }

    @Test
    fun rejectsPathTraversalOnceCanonicalized() {
        // Executor canonicalizes first (FileUtils.getCanonicalPath). After resolving
        // ~/.shortcuts/../.bashrc or ~/.shortcuts/foo/../../usr/bin/id the path is
        // outside the allowed directories.
        assertFalse(ShortcutCatalog.isAllowedScriptPath("$home/.bashrc"))
        assertFalse(ShortcutCatalog.isAllowedScriptPath("/data/data/com.termux/files/usr/bin/id"))
    }

    @Test
    fun iconPathsMustBeUnderIconsOrDataHome() {
        assertTrue(ShortcutCatalog.isAllowedIconPath("$icons/hello.png"))
        assertTrue(ShortcutCatalog.isAllowedIconPath("$dataHome/hello.png"))
        assertFalse(ShortcutCatalog.isAllowedIconPath("$shortcuts/hello.png"))
        assertFalse(ShortcutCatalog.isAllowedIconPath(icons))
        assertFalse(ShortcutCatalog.isAllowedIconPath("$home/hello.png"))
    }

    @Test
    fun backgroundTaskIsImmediateParentNamedTasks() {
        assertTrue(ShortcutCatalog.isBackgroundTask("$tasks/job"))
        assertFalse(ShortcutCatalog.isBackgroundTask("$shortcuts/hello"))
        assertFalse(ShortcutCatalog.isBackgroundTask("$tasks/subdir/job"))
        assertFalse(ShortcutCatalog.isBackgroundTask("$dataHome/tasks"))
    }

    @Test
    fun listingRejectsHiddenNamesIconsDirBrokenLinksAndForeignPaths() {
        assertFalse(ShortcutCatalog.acceptListing(".hidden", "$shortcuts/.hidden", shortcuts, true))
        assertFalse(ShortcutCatalog.acceptListing("icons", icons, shortcuts, true))
        assertFalse(ShortcutCatalog.acceptListing("hello", "$shortcuts/hello", shortcuts, false))
        assertFalse(ShortcutCatalog.acceptListing("hello", "/tmp/hello", "/tmp", true))
        assertTrue(ShortcutCatalog.acceptListing("hello", "$shortcuts/hello", shortcuts, true))
        assertTrue(ShortcutCatalog.acceptListing("tasks", tasks, shortcuts, true))
        assertTrue(ShortcutCatalog.acceptListing("job", "$tasks/job", tasks, true))
        // Allowed roots that start with a dot are still hidden when listed by name.
        assertFalse(ShortcutCatalog.acceptListing(".shortcuts", shortcuts, home, true))
        assertFalse(ShortcutCatalog.acceptListing(".termux", dataHome, home, true))
    }

    @Test
    fun displayLabelIncludesParentWhenNested() {
        assertEquals("hello", ShortcutCatalog.displayLabel("$shortcuts/hello", 0))
        assertEquals("tasks/job", ShortcutCatalog.displayLabel("$tasks/job", 1))
    }
}
