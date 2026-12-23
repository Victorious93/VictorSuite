package com.termux.victor.companions

/**
 * The VictorSuite companion add-ons (Victorious forks of the Termux plugin apps).
 * Every one is optional: VictorSuite works fully without any of them, and each
 * companion keeps working on its own. VictorTasker is not here on purpose; it
 * lives inside DroidCommand AI instead of being a Termux:Tasker fork.
 *
 * [packageIds] lists the ids we recognise, newest first. The Termux plugin
 * model needs the add-on to share VictorSuite's `sharedUserId` (`com.termux`)
 * and signing key, so the forks are expected to keep the upstream ids until
 * the owner decides otherwise.
 */
data class CompanionSpec(
    val id: String,
    val displayName: String,
    val forkRepo: String,
    val upstreamRepo: String,
    val packageIds: List<String>,
    val summary: String,
    val needsSharedUser: Boolean = true,
    /** Built into VictorSuite; the Companion Apps screen should not treat it as a required APK install. */
    val builtIn: Boolean = false,
    /** When true, the in-app feature is used even if the standalone APK is installed. */
    val inAppTakesPrecedence: Boolean = false,
    /**
     * Repository whose GitHub releases carry this companion's installable APK.
     * Companions that must share VictorSuite's signing key are built and signed by
     * VictorSuite's own CI (`.github/workflows/companions.yml`) and published as
     * releases of this repository, under [releaseTagPrefix].
     */
    val releaseRepo: String = forkRepo,
    /** When set, only releases whose tag starts with this prefix belong to the companion. */
    val releaseTagPrefix: String? = null,
)

object CompanionCatalog {
    const val OWNER = "Victorious93"
    const val SUITE_REPO = "$OWNER/VictorSuite"

    val ALL: List<CompanionSpec> = listOf(
        CompanionSpec(
            "x11", "VictorX11", "$OWNER/VictorX11", "termux/termux-x11",
            listOf("com.termux.x11"),
            "X11 server for desktop Linux apps from proot distros. VictorSuite's X11 runs here (the old built-in X11 was removed): install the VictorX11 sharedUid build signed with VictorSuite's key, or upstream Termux:X11, then run termux-x11 in the terminal.",
            needsSharedUser = false,
            releaseRepo = SUITE_REPO,
            releaseTagPrefix = "companion-x11-",
        ),
        CompanionSpec(
            "gui", "VictorGUI", "$OWNER/VictorGUI", "termux/termux-gui",
            listOf("com.termux.gui"),
            "Native Android views driven from scripts. Built into VictorSuite; turn it on in Settings and install a termux-gui library (for example pip install termuxgui). A separate Termux:GUI APK is not required, and the built-in copy answers scripts even if one is installed.",
            builtIn = true,
            inAppTakesPrecedence = true,
        ),
        CompanionSpec(
            "float", "VictorFloat", "$OWNER/VictorFloat", "termux/termux-float",
            listOf("com.termux.window"),
            "Floating terminal window over other apps. VictorSuite also has a built-in floating window (drawer, Floating Window); this standalone app is optional.",
            releaseRepo = SUITE_REPO,
            releaseTagPrefix = "companion-float-",
        ),
        CompanionSpec(
            "widget", "VictorWidget", "$OWNER/VictorWidget", "termux/termux-widget",
            listOf("com.termux.widget"),
            "Home-screen shortcuts to scripts in ~/.shortcuts (and ~/.shortcuts/tasks for background). Built into VictorSuite; add the VictorSuite widget or pin a shortcut from your launcher. A separate APK is not required. If Termux:Widget or VictorWidget is also installed, both can appear on the home screen — they are separate providers.",
            builtIn = true,
            inAppTakesPrecedence = false,
        ),
        CompanionSpec(
            "boot", "VictorBoot", "$OWNER/VictorBoot", "termux/termux-boot",
            listOf("com.termux.boot"),
            "Runs scripts in ~/.termux/boot at device start. Built into VictorSuite now (Settings toggle, on by default); this standalone app is optional and, if installed, does the job instead.",
            releaseRepo = SUITE_REPO,
            releaseTagPrefix = "companion-boot-",
        ),
        CompanionSpec(
            "styling", "VictorStyling", "$OWNER/VictorStyling", "termux/termux-styling",
            listOf("com.termux.styling"),
            "Colour schemes and fonts, including Victorious Neon. Built into VictorSuite; long-press Style in the terminal. A separate APK is not required, and the in-app picker is used even if one is installed.",
            builtIn = true,
            inAppTakesPrecedence = true,
        ),
        CompanionSpec(
            "api", "VictorAPI", "$OWNER/VictorAPI", "termux/termux-api",
            listOf("com.termux.api"),
            "Android APIs (battery, clipboard, sensors...) for the shell. Built into VictorSuite; turn it on in Settings and install the termux-api package for the scripts. A separate Termux:API APK is not required, and the in-app helper is used even if one is installed.",
            builtIn = true,
            inAppTakesPrecedence = true,
        ),
    )

    fun byId(id: String): CompanionSpec? = ALL.firstOrNull { it.id == id }
}
