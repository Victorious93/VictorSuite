package com.termux.victor.config.other;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VsGitHubVersionTest {
    @Test
    public void newerTagShowsBadge() {
        assertTrue(VsGitHubVersion.isNewerRelease("v0.118.3.56", "0.118.3.55"));
        assertTrue(VsGitHubVersion.isNewerRelease("VictorSuite v0.119.0", "0.118.3.55"));
    }

    @Test
    public void sameOrOlderTagHidesBadge() {
        assertFalse(VsGitHubVersion.isNewerRelease("v0.118.3.55", "0.118.3.55"));
        assertFalse(VsGitHubVersion.isNewerRelease("v0.118.3", "0.118.3.55"));
        assertFalse(VsGitHubVersion.isNewerRelease(null, "0.118.3.55"));
        assertFalse(VsGitHubVersion.isNewerRelease("", "0.118.3.55"));
    }

    @Test
    public void companionReleasesAreSkippedWhenPickingTheSuiteTag() {
        assertEquals("v0.118.3.66", VsGitHubVersion.firstSuiteTag(java.util.Arrays.asList(
            "companion-x11-v1.03.01-g1a2b3c4", "companion-float-v0.17.0-gabcdef0", "v0.118.3.66", "v0.118.3.65")));
        assertNull(VsGitHubVersion.firstSuiteTag(java.util.Arrays.asList("companion-boot-v0.8.1-g1234567")));
        assertNull(VsGitHubVersion.firstSuiteTag(null));
    }
}
