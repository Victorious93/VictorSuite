package com.termux.gui

// VictorSuite add {@
/**
 * Notification channel ids used by the built-in Termux:GUI.
 *
 * VictorSuite and Termux:GUI share one package, so they share one set of notification channels. Channels
 * that scripts create are namespaced, so a script can neither post into nor delete VictorSuite's own
 * channels, and "delete all notification channels" in the Termux:GUI settings only removes these.
 */
object GuiNotificationChannels {
    const val PREFIX = "termux_gui_"

    /** Channel for the Termux:GUI foreground service notification (upstream id: "service"). */
    const val SERVICE = PREFIX + "service"

    private const val SCRIPT_PREFIX = PREFIX + "script_"

    /** The real channel id for a channel id a script asked for. */
    @JvmStatic
    fun forScript(id: String): String = SCRIPT_PREFIX + id

    /** True for channels the built-in Termux:GUI created. */
    @JvmStatic
    fun isGuiChannel(id: String): Boolean = id.startsWith(PREFIX)
}
// @}
