package com.termux.victor.settings

import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.termux.victor.util.UUtils
import com.termux.api.TermuxApiEmbed
import com.termux.gui.GUIConfigActivity // VictorSuite add: built-in Termux:GUI
import com.termux.gui.TermuxGuiEmbed // VictorSuite add: built-in Termux:GUI
import com.termux.R
import com.termux.victor.victorfiles.VictorFilesPanel
import com.termux.victor.assistant.AssistantSettings
import com.termux.victor.boot.BootSettings
import com.termux.victor.theme.FleetThemeBinding // VictorSuite add: fleet theme
import com.termux.victor.remotecontrol.android.RemoteControlSettings // VictorSuite add
import com.termux.victor.ftp.utils.UserSetManage
import com.termux.victor.process.PhantomLimit // VictorSuite add: background process limit
import com.termux.victor.url.FileUrl
import com.termux.victor.utils.FileHttpUtils.Companion.get
import com.topjohnwu.superuser.Shell
import com.zp.z_file.util.LogUtils
import java.io.File

class VictorSuiteSettingsActivity : AppCompatActivity() {

    private val vsDownloadServicesSwitch by lazy {findViewById<SwitchCompat>(R.id.vs_download_services_switch)}
    private val vsDownloadServicesLl by lazy {findViewById<LinearLayout>(R.id.vs_download_services_ll)}

    private val inputMethodTriggerCloseSwitch by lazy {findViewById<SwitchCompat>(R.id.input_method_trigger_close_switch)}
    private val inputMethodTriggerCloseLl by lazy {findViewById<LinearLayout>(R.id.input_method_trigger_close_ll)}

    private val styleTriggerOffSwitch by lazy {findViewById<SwitchCompat>(R.id.style_trigger_off_switch)}
    private val styleTriggerOffLl by lazy {findViewById<LinearLayout>(R.id.style_trigger_off_ll)}

    private val isToolShowSwitch by lazy {findViewById<SwitchCompat>(R.id.is_tool_show_switch)}
    private val isToolShowLl by lazy {findViewById<LinearLayout>(R.id.is_tool_show_ll)}

    private val forceUseNumpadSwitch by lazy {findViewById<SwitchCompat>(R.id.force_use_numpad_switch)}
    private val forceUseNumpadLl by lazy {findViewById<LinearLayout>(R.id.force_use_numpad_ll)}

    private val logOutputSwitch by lazy {findViewById<SwitchCompat>(R.id.log_output_switch)}
    private val logOutputLl by lazy {findViewById<LinearLayout>(R.id.log_output_ll)}

    private val shellTermuxSwitch by lazy {findViewById<SwitchCompat>(R.id.shell_termux_switch)}
    private val shellTermuxLl by lazy {findViewById<LinearLayout>(R.id.shell_termux_ll)}

    private val volumeFunctionSwitch by lazy {findViewById<SwitchCompat>(R.id.volume_function_switch)}
    private val volumeFunctionLl by lazy {findViewById<LinearLayout>(R.id.volume_function_ll)}

    private val foldMenuCloseSwitch by lazy {findViewById<SwitchCompat>(R.id.fold_menu_close_switch)}
    private val foldMenuCloseLl by lazy {findViewById<LinearLayout>(R.id.fold_menu_close_ll)}

    private val mainMenuConfigCloseSwitch by lazy {findViewById<SwitchCompat>(R.id.main_menu_config_close_switch)}
    private val mainMenuConfigCloseLl by lazy {findViewById<LinearLayout>(R.id.main_menu_config_close_ll)}

    private val termuxApiEmbedSwitch by lazy {findViewById<SwitchCompat>(R.id.termux_api_embed_switch)}
    private val termuxApiEmbedLl by lazy {findViewById<LinearLayout>(R.id.termux_api_embed_ll)}
    // VictorSuite add {@ built-in Termux:GUI
    private val termuxGuiEmbedSwitch by lazy {findViewById<SwitchCompat>(R.id.termux_gui_embed_switch)}
    private val termuxGuiEmbedLl by lazy {findViewById<LinearLayout>(R.id.termux_gui_embed_ll)}
    private val termuxGuiSettingsLl by lazy {findViewById<LinearLayout>(R.id.termux_gui_settings_ll)}
    // @}

    private val victorFilesPanelSwitch by lazy {findViewById<SwitchCompat>(R.id.victorfiles_panel_switch)}
    private val victorFilesPanelLl by lazy {findViewById<LinearLayout>(R.id.victorfiles_panel_ll)}
    // VictorSuite add {@ terminal assistant (??)
    private val assistantSwitch by lazy {findViewById<SwitchCompat>(R.id.assistant_switch)}
    private val bootRunnerSwitch by lazy {findViewById<SwitchCompat>(R.id.boot_runner_switch)} // VictorSuite add: boot runner
    private val bootRunnerLl by lazy {findViewById<LinearLayout>(R.id.boot_runner_ll)}
    private val assistantLl by lazy {findViewById<LinearLayout>(R.id.assistant_ll)}
    // @}
    // VictorSuite add {@ fleet remote-control envelope v1
    private val remoteControlSwitch by lazy {findViewById<SwitchCompat>(R.id.remote_control_switch)}
    private val remoteControlLl by lazy {findViewById<LinearLayout>(R.id.remote_control_ll)}
    private val remoteControlPairingsLl by lazy {findViewById<LinearLayout>(R.id.remote_control_pairings_ll)}
    // @}
    private val phantomLimitLl by lazy {findViewById<LinearLayout>(R.id.phantom_limit_ll)} // VictorSuite add: background process limit

    // VictorSuite add: fleet theme for this settings screen's chrome (View/XML only)
    private val fleetTheme by lazy { FleetThemeBinding(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_victor_suite_settings)
        initView()
        initStatus()
    }

    override fun onStart() {
        super.onStart()
        fleetTheme.onStart()
    }

    override fun onStop() {
        fleetTheme.onStop()
        super.onStop()
    }

    private fun initView() {
        setSwitchStatus(vsDownloadServicesSwitch, vsDownloadServicesLl)
        setSwitchStatus(inputMethodTriggerCloseSwitch, inputMethodTriggerCloseLl)
        setSwitchStatus(styleTriggerOffSwitch, styleTriggerOffLl)
        setSwitchStatus(isToolShowSwitch, isToolShowLl)
        setSwitchStatus(forceUseNumpadSwitch, forceUseNumpadLl)
        setSwitchStatus(logOutputSwitch, logOutputLl)
        setSwitchStatus(shellTermuxSwitch, shellTermuxLl)
        setSwitchStatus(volumeFunctionSwitch, volumeFunctionLl)
        setSwitchStatus(foldMenuCloseSwitch, foldMenuCloseLl)
        setSwitchStatus(mainMenuConfigCloseSwitch, mainMenuConfigCloseLl)
        setSwitchStatus(termuxApiEmbedSwitch, termuxApiEmbedLl)
        setSwitchStatus(termuxGuiEmbedSwitch, termuxGuiEmbedLl) // VictorSuite add: built-in Termux:GUI
        termuxGuiSettingsLl.setOnClickListener { openTermuxGuiSettings() } // VictorSuite add
        setSwitchStatus(victorFilesPanelSwitch, victorFilesPanelLl)
        setSwitchStatus(assistantSwitch, assistantLl) // VictorSuite add: ?? assistant
        setSwitchStatus(bootRunnerSwitch, bootRunnerLl) // VictorSuite add: boot runner
        setSwitchStatus(remoteControlSwitch, remoteControlLl) // VictorSuite add
        remoteControlPairingsLl.setOnClickListener { showPairingsDialog() } // VictorSuite add
        phantomLimitLl.setOnClickListener { showPhantomLimitDialog() } // VictorSuite add: background process limit
    }

    private fun initStatus() {
        val vsUserBean = UserSetManage.get().getVsUserBean()
        vsDownloadServicesSwitch.isChecked = vsUserBean.isOpenDownloadFileServices
        inputMethodTriggerCloseSwitch.isChecked = vsUserBean.isInputMethodTriggerClose
        styleTriggerOffSwitch.isChecked = vsUserBean.isStyleTriggerOff
        isToolShowSwitch.isChecked = vsUserBean.isToolShow
        forceUseNumpadSwitch.isChecked = vsUserBean.isForceUseNumpad
        logOutputSwitch.isChecked = vsUserBean.isOutputLOG
        shellTermuxSwitch.isChecked = isShellTermux()
        volumeFunctionSwitch.isChecked = vsUserBean.isResetVolume
        foldMenuCloseSwitch.isChecked = vsUserBean.isCloseFoldMenu
        mainMenuConfigCloseSwitch.isChecked = vsUserBean.isDisableMainConfigMenu
        termuxApiEmbedSwitch.isChecked = TermuxApiEmbed.isEnabled(this)
        termuxGuiEmbedSwitch.isChecked = TermuxGuiEmbed.isEnabled(this) // VictorSuite add
        victorFilesPanelSwitch.isChecked = VictorFilesPanel.isEnabled(this)
        assistantSwitch.isChecked = AssistantSettings.isEnabled(this) // VictorSuite add
        bootRunnerSwitch.isChecked = BootSettings.isEnabled(this) // VictorSuite add
        remoteControlSwitch.isChecked = RemoteControlSettings.isExternalControlEnabled(this) // VictorSuite add
    }

    // VictorSuite add {@ built-in Termux:GUI: its own settings screen (service timeout, log level, channels)
    private fun openTermuxGuiSettings() {
        if (!TermuxGuiEmbed.isEnabled(this)) {
            Toast.makeText(this, UUtils.getString(R.string.termux_gui_settings_off_toast), Toast.LENGTH_LONG).show()
            return
        }
        startActivity(android.content.Intent(this, GUIConfigActivity::class.java))
    }
    // @}

    private fun setSwitchStatus(switchCompat: SwitchCompat, linearLayout: LinearLayout) {
        linearLayout.setOnClickListener {
            switchCompat.isChecked = !(switchCompat.isChecked)
        }
        switchCompat.setOnCheckedChangeListener { buttonView, isChecked ->
            val vsUserBean = UserSetManage.get().getVsUserBean()
            when (switchCompat) {
                vsDownloadServicesSwitch -> {
                    vsUserBean.isOpenDownloadFileServices = switchCompat.isChecked
                    Thread {
                        if (isChecked) {
                            if (!get().isServicesRun()) {
                                get().bootHttp()
                            }
                        } else {
                            get().stopServer()
                        }
                    }.start()
                }
                inputMethodTriggerCloseSwitch -> {
                    vsUserBean.isInputMethodTriggerClose = switchCompat.isChecked
                }
                styleTriggerOffSwitch -> {
                    vsUserBean.isStyleTriggerOff = switchCompat.isChecked
                }
                isToolShowSwitch -> {
                    vsUserBean.isToolShow = switchCompat.isChecked
                }
                forceUseNumpadSwitch -> {
                    vsUserBean.isForceUseNumpad = switchCompat.isChecked
                }
                logOutputSwitch -> {
                    vsUserBean.isOutputLOG = switchCompat.isChecked
                    LogUtils.isShow = switchCompat.isChecked
                }
                shellTermuxSwitch -> {
                    if (shellTermuxSwitch.isChecked) {
                        writerShellTermux()
                    } else {
                        File(FileUrl.timerShellExecFile).delete()
                    }

                }
                volumeFunctionSwitch -> {
                    vsUserBean.isResetVolume = switchCompat.isChecked
                }
                foldMenuCloseSwitch -> {
                    vsUserBean.isCloseFoldMenu = switchCompat.isChecked
                    //Toast.makeText(this, UUtils.getString(R.string.vs_command_path_ok), Toast.LENGTH_SHORT).show()
                }
                mainMenuConfigCloseSwitch -> {
                    vsUserBean.isDisableMainConfigMenu = switchCompat.isChecked
                    //Toast.makeText(this, UUtils.getString(R.string.vs_command_path_ok), Toast.LENGTH_SHORT).show()
                }
                victorFilesPanelSwitch -> {
                    VictorFilesPanel.setEnabled(this, isChecked)
                }
                assistantSwitch -> {
                    if (isChecked != AssistantSettings.isEnabled(this)) {
                        AssistantSettings.setEnabled(this, isChecked)
                        Toast.makeText(
                            this,
                            UUtils.getString(if (isChecked) R.string.vs_assistant_on_toast else R.string.vs_assistant_off_toast),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                bootRunnerSwitch -> {
                    if (isChecked != BootSettings.isEnabled(this)) {
                        BootSettings.setEnabled(this, isChecked)
                        Toast.makeText(
                            this,
                            UUtils.getString(if (isChecked) R.string.vs_boot_on_toast else R.string.vs_boot_off_toast),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                remoteControlSwitch -> {
                    // VictorSuite add: only act on a real change (also fires on initial state).
                    if (isChecked != RemoteControlSettings.isExternalControlEnabled(this)) {
                        RemoteControlSettings.setExternalControlEnabled(this, isChecked)
                        Toast.makeText(
                            this,
                            UUtils.getString(if (isChecked) R.string.remote_control_on_toast else R.string.remote_control_off_toast),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                // VictorSuite add {@ built-in Termux:GUI
                termuxGuiEmbedSwitch -> {
                    // Also fires while the screen sets its initial state; only act on a real change.
                    if (isChecked != TermuxGuiEmbed.isEnabled(this)) {
                        TermuxGuiEmbed.setEnabled(this, isChecked)
                        Toast.makeText(
                            this,
                            UUtils.getString(if (isChecked) R.string.termux_gui_embed_on_toast else R.string.termux_gui_embed_off_toast),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                // @}
                termuxApiEmbedSwitch -> {
                    // Also fires while the screen sets its initial state; only act on a real change.
                    if (isChecked != TermuxApiEmbed.isEnabled(this)) {
                        TermuxApiEmbed.setEnabled(this, isChecked)
                        Toast.makeText(
                            this,
                            UUtils.getString(if (isChecked) R.string.termux_api_embed_on_toast else R.string.termux_api_embed_off_toast),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            UserSetManage.get().setVsUserBean(vsUserBean)
        }
    }

    // VictorSuite add {@
    private fun showPairingsDialog() {
        val input = EditText(this)
        input.setText(RemoteControlSettings.formatPairingsText(RemoteControlSettings.pairings(this)))
        input.hint = "ai.droidcommand.app=controller"
        AlertDialog.Builder(this)
            .setTitle(R.string.remote_control_pairings_title)
            .setMessage(R.string.remote_control_pairings_summary)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                RemoteControlSettings.setPairings(this, RemoteControlSettings.parsePairingsText(input.text.toString()))
                Toast.makeText(this, R.string.remote_control_pairings_saved, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    // @}

    // VictorSuite add {@ background process limit (PhantomLimit, adapted from Tessera)
    // Nothing runs as root until the user picks an action and confirms it.
    private fun showPhantomLimitDialog() {
        val stateText = getString(when (PhantomLimit.state(this)) {
            PhantomLimit.State.NOT_LIMITED -> R.string.phantom_limit_state_not_limited
            PhantomLimit.State.LIFTED -> R.string.phantom_limit_state_lifted
            PhantomLimit.State.LIMITED -> R.string.phantom_limit_state_limited
            PhantomLimit.State.UNKNOWN_WITHOUT_ROOT -> R.string.phantom_limit_state_unknown
        })
        val header = android.widget.TextView(this).apply {
            text = getString(R.string.phantom_limit_title) + "\n\n" + stateText
            setPadding(48, 40, 48, 16)
            textSize = 15f
        }
        val actions = arrayOf(
            getString(R.string.phantom_limit_check_root),
            getString(R.string.phantom_limit_lift_root),
            getString(R.string.phantom_limit_restore_root),
            getString(R.string.phantom_limit_copy_adb),
        )
        AlertDialog.Builder(this)
            .setCustomTitle(header)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> runPhantomLimitRoot({ PhantomLimit.liftedWithRoot() }) { lifted ->
                        when (lifted) {
                            true -> R.string.phantom_limit_root_lifted
                            false -> R.string.phantom_limit_root_limited
                            null -> R.string.phantom_limit_failed
                        }
                    }
                    1 -> confirmPhantomLimit(R.string.phantom_limit_lift_confirm) {
                        runPhantomLimitRoot({ PhantomLimit.lift() }) { ok ->
                            if (ok) R.string.phantom_limit_done else R.string.phantom_limit_failed
                        }
                    }
                    2 -> confirmPhantomLimit(R.string.phantom_limit_restore_confirm) {
                        runPhantomLimitRoot({ PhantomLimit.restore() }) { ok ->
                            if (ok) R.string.phantom_limit_done else R.string.phantom_limit_failed
                        }
                    }
                    3 -> {
                        val clipboard = getSystemService(android.content.ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("adb", PhantomLimit.adbCommand()))
                        Toast.makeText(this, R.string.phantom_limit_copied, Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmPhantomLimit(message: Int, onYes: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(R.string.phantom_limit_title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok) { _, _ -> onYes() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun <T> runPhantomLimitRoot(work: () -> T, result: (T) -> Int) {
        Thread {
            val value = work()
            runOnUiThread {
                if (!isFinishing) Toast.makeText(this, result(value), Toast.LENGTH_LONG).show()
            }
        }.start()
    }
    // @}

    private fun writerShellTermux() {
        val file = File(FileUrl.timerShellExecFile)
        if (!file.exists()) {
            UUtils.writerFile("runcommand/execTermuxEnv.sh", file)
            Shell.cmd("shell_chmod").exec()
        }
    }

    private fun isShellTermux(): Boolean {
        val file = File(FileUrl.timerShellExecFile)
        return file.exists()
    }

}
