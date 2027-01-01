package com.termux.victor.dialog;

import android.app.Application;
import com.termux.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class, qualifiers = "en")
public class OnboardingCopyTest {
    @Test public void storagePromptExplainsPurposeWithoutDirectoryDump() {
        Application app = RuntimeEnvironment.getApplication();
        String message = app.getString(R.string.vs_need_your_internal_storage_permissions_t);
        assertTrue(message.contains("backups"));
        assertTrue(message.contains("permission"));
        assertFalse(message.contains("xinhao"));
        assertFalse(message.contains("Internal storage/"));
        assertTrue(message.length() < 200);
    }

    @Test public void layoutPromptAndTipAreConcise() {
        Application app = RuntimeEnvironment.getApplication();
        String layout = app.getString(R.string.vs_usage_habits_content);
        assertTrue(layout.contains("Termux"));
        assertTrue(layout.contains("VictorSuite"));
        assertTrue(layout.contains("Settings"));
        assertTrue(layout.length() < 180);
        assertTrue(app.getString(R.string.vs_guide).length() < 180);
    }
}
