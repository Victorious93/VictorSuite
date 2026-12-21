package com.termux.victor.hak5

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.termux.shared.termux.TermuxConstants
import android.os.Handler
import android.os.Looper
import android.text.format.Formatter
import java.io.File
import com.termux.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Phase 1 Hak5 companion screen: authorized-use gate, Tetra reachability / firmware
 * detection over Wi-Fi/LAN, status, and the list of every supported Hak5 device (plan D4).
 * No USB code. No offensive actions.
 */
class Hak5CompanionActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()

    private lateinit var gatePanel: LinearLayout
    private lateinit var gateStatus: TextView
    private lateinit var gateAckButton: Button
    private lateinit var hostInput: EditText
    private lateinit var portInput: EditText
    private lateinit var tokenInput: EditText
    private lateinit var saveButton: Button
    private lateinit var checkButton: Button
    private lateinit var statusReachable: TextView
    private lateinit var statusFirmware: TextView
    private lateinit var statusDetail: TextView
    private lateinit var progress: ProgressBar
    private lateinit var devicesContainer: LinearLayout
    private lateinit var usbScanButton: Button
    private lateinit var usbStatus: TextView
    private lateinit var captureStatus: TextView
    private lateinit var captureStart: Button
    private lateinit var captureStop: Button
    private lateinit var captureFiles: LinearLayout
    private lateinit var turtleHost: EditText
    private lateinit var turtlePassword: EditText
    private lateinit var turtleRead: Button
    private lateinit var turtleResult: TextView
    private lateinit var squirrelHost: EditText
    private lateinit var squirrelPassword: EditText
    private lateinit var squirrelRead: Button
    private lateinit var squirrelWeb: Button
    private lateinit var squirrelResult: TextView
    private val sshPins by lazy { getSharedPreferences("victorsuite_hak5_pins", MODE_PRIVATE) }

    /** One read-only SSH status panel (LAN Turtle H4, Packet Squirrel H5). */
    private class SshPanel(
        val deviceId: String,
        val pinPrefix: String,
        val auditTag: String,
        val commands: List<LanTurtleStatus.Command>,
        val showModules: Boolean,
        val host: EditText,
        val password: EditText,
        val read: Button,
        val result: TextView,
    )

    private lateinit var turtlePanel: SshPanel
    private lateinit var squirrelPanel: SshPanel
    private var captureIface: String? = null
    private val capturesDir by lazy { File(TermuxConstants.TERMUX_HOME_DIR_PATH, "captures") }
    private val capture by lazy {
        Hak5CaptureController(capturesDir, TermuxConstants.TERMUX_PREFIX_DIR_PATH, applicationInfo.uid)
    }
    private val capHandler = Handler(Looper.getMainLooper())
    private val capCheck = object : Runnable {
        override fun run() {
            if (capture.running == null) return
            executor.execute {
                val stopped = capture.enforceCaps()
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (stopped) {
                        Hak5AuditLog.log(this@Hak5CompanionActivity, event = "HAK5_CAPTURE_AUTO_STOP", detail = null)
                        refreshCaptureUi()
                    } else {
                        capHandler.postDelayed(this, CAP_CHECK_MS)
                    }
                }
            }
        }
    }
    private var pendingCopy: File? = null
    private val saveCopy = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.tcpdump.pcap")
    ) { uri ->
        val src = pendingCopy
        pendingCopy = null
        if (uri == null || src == null) return@registerForActivityResult
        executor.execute {
            val ok = try {
                contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } } != null
            } catch (_: Exception) {
                false
            }
            runOnUiThread {
                Toast.makeText(
                    this,
                    if (ok) R.string.hak5_capture_copy_done else R.string.hak5_capture_copy_failed,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    private lateinit var revokeButton: Button

    private var lastCapabilities: CapabilityMap? = null

    private lateinit var statusDevice: TextView
    private lateinit var connectButton: Button
    private lateinit var commandLogButton: Button
    private lateinit var modulesEmpty: TextView
    private lateinit var modulesContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hak5_companion)
        bindViews()
        loadSettingsIntoForm()
        refreshGateUi()
        refreshCachedStatus()
        renderDevices()
        wireClicks()
        refreshCaptureUi()
    }

    override fun onDestroy() {
        super.onDestroy()
        capHandler.removeCallbacks(capCheck)
        // Never leave tcpdump running once the screen is gone.
        if (capture.running != null) {
            val c = capture
            Thread { c.stop() }.start()
            Hak5AuditLog.log(this, event = "HAK5_CAPTURE_STOP", detail = "reason=screen_closed")
        }
        executor.shutdownNow()
    }

    private fun bindViews() {
        gatePanel = findViewById(R.id.hak5_gate_panel)
        gateStatus = findViewById(R.id.hak5_gate_status)
        gateAckButton = findViewById(R.id.hak5_gate_ack_button)
        hostInput = findViewById(R.id.hak5_host_input)
        portInput = findViewById(R.id.hak5_port_input)
        tokenInput = findViewById(R.id.hak5_token_input)
        saveButton = findViewById(R.id.hak5_save_button)
        checkButton = findViewById(R.id.hak5_check_button)
        statusReachable = findViewById(R.id.hak5_status_reachable)
        statusFirmware = findViewById(R.id.hak5_status_firmware)
        statusDetail = findViewById(R.id.hak5_status_detail)
        progress = findViewById(R.id.hak5_progress)
        devicesContainer = findViewById(R.id.hak5_devices_container)
        usbScanButton = findViewById(R.id.hak5_usb_scan_button)
        usbStatus = findViewById(R.id.hak5_usb_status)
        captureStatus = findViewById(R.id.hak5_capture_status)
        captureStart = findViewById(R.id.hak5_capture_start)
        captureStop = findViewById(R.id.hak5_capture_stop)
        captureFiles = findViewById(R.id.hak5_capture_files)
        turtleHost = findViewById(R.id.hak5_turtle_host)
        turtlePassword = findViewById(R.id.hak5_turtle_password)
        turtleRead = findViewById(R.id.hak5_turtle_read)
        turtleResult = findViewById(R.id.hak5_turtle_result)
        squirrelHost = findViewById(R.id.hak5_squirrel_host)
        squirrelPassword = findViewById(R.id.hak5_squirrel_password)
        squirrelRead = findViewById(R.id.hak5_squirrel_read)
        squirrelWeb = findViewById(R.id.hak5_squirrel_web)
        squirrelResult = findViewById(R.id.hak5_squirrel_result)
        turtlePanel = SshPanel(
            Hak5DeviceRegistry.LAN_TURTLE, "lan_turtle", "TURTLE", LanTurtleStatus.COMMANDS, true,
            turtleHost, turtlePassword, turtleRead, turtleResult
        )
        squirrelPanel = SshPanel(
            Hak5DeviceRegistry.PACKET_SQUIRREL, "packet_squirrel", "SQUIRREL", LanTurtleStatus.PACKET_SQUIRREL_COMMANDS,
            false, squirrelHost, squirrelPassword, squirrelRead, squirrelResult
        )
        revokeButton = findViewById(R.id.hak5_revoke_button)
        statusDevice = findViewById(R.id.hak5_status_device)
        connectButton = findViewById(R.id.hak5_connect_button)
        commandLogButton = findViewById(R.id.hak5_command_log_button)
        modulesEmpty = findViewById(R.id.hak5_modules_empty)
        modulesContainer = findViewById(R.id.hak5_modules_container)
    }

    private fun loadSettingsIntoForm() {
        hostInput.setText(Hak5ConfigStore.getHost(this))
        portInput.setText(Hak5ConfigStore.getPort(this).toString())
        val token = Hak5ConfigStore.getApiToken(this)
        if (!token.isNullOrBlank()) {
            tokenInput.hint = getString(R.string.hak5_token_saved_hint)
        }
    }

    private fun refreshGateUi() {
        val ack = Hak5AuthGate.isAcknowledged(this)
        gatePanel.visibility = if (ack) View.GONE else View.VISIBLE
        val featuresEnabled = ack
        hostInput.isEnabled = featuresEnabled
        portInput.isEnabled = featuresEnabled
        tokenInput.isEnabled = featuresEnabled
        saveButton.isEnabled = featuresEnabled
        checkButton.isEnabled = featuresEnabled
        connectButton.isEnabled = featuresEnabled
        usbScanButton.isEnabled = featuresEnabled
        if (::turtleRead.isInitialized) turtleRead.isEnabled = featuresEnabled
        if (::squirrelRead.isInitialized) {
            squirrelRead.isEnabled = featuresEnabled
            squirrelWeb.isEnabled = featuresEnabled
        }
        revokeButton.isEnabled = ack
        if (::captureStart.isInitialized) refreshCaptureUi()
        if (ack) {
            val at = Hak5AuthGate.acknowledgedAt(this) ?: 0L
            gateStatus.text = getString(R.string.hak5_gate_status_ok, formatTime(at))
        } else {
            gateStatus.text = getString(R.string.hak5_gate_status_locked)
        }
    }

    private fun refreshCachedStatus() {
        val reachable = Hak5ConfigStore.getLastReachable(this)
        val checkedAt = Hak5ConfigStore.getLastCheckedAt(this)
        val firmware = Hak5ConfigStore.getLastFirmware(this)
        if (checkedAt <= 0L) {
            statusReachable.text = getString(R.string.hak5_status_unknown)
            statusFirmware.text = ""
            statusDetail.text = getString(R.string.hak5_status_never_checked)
            return
        }
        statusReachable.text = if (reachable) {
            getString(R.string.hak5_status_online)
        } else {
            getString(R.string.hak5_status_offline)
        }
        statusFirmware.text = when {
            firmware.isNullOrBlank() -> getString(R.string.hak5_firmware_unknown_limited)
            firmware == "unknown" -> getString(R.string.hak5_firmware_unknown_limited)
            else -> getString(R.string.hak5_firmware_detected, firmware)
        }
        statusDetail.text = getString(R.string.hak5_status_last_checked, formatTime(checkedAt))
    }

    private fun wireClicks() {
        gateAckButton.setOnClickListener { showAckDialog() }
        saveButton.setOnClickListener { saveSettings() }
        checkButton.setOnClickListener { runConnectionCheck() }
        revokeButton.setOnClickListener { confirmRevoke() }
        usbScanButton.setOnClickListener { runUsbScan() }
        captureStart.setOnClickListener { confirmCaptureStart() }
        captureStop.setOnClickListener { stopCapture() }
        turtleRead.setOnClickListener { readSsh(turtlePanel) }
        squirrelRead.setOnClickListener { readSsh(squirrelPanel) }
        squirrelWeb.setOnClickListener { openSquirrelWeb() }
        connectButton.setOnClickListener { runLogin() }
        commandLogButton.setOnClickListener {
            startActivity(Intent(this, Hak5CommandLogActivity::class.java))
        }
    }

    private fun showAckDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.hak5_gate_dialog_title)
            .setMessage(R.string.hak5_gate_dialog_message)
            .setPositiveButton(R.string.hak5_gate_ack_button) { _, _ ->
                val ok = Hak5AuthGate.acknowledge(this, Hak5AuthGate.ACK_STATEMENT)
                if (ok) {
                    Toast.makeText(this, R.string.hak5_gate_ack_done, Toast.LENGTH_SHORT).show()
                    refreshGateUi()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmRevoke() {
        AlertDialog.Builder(this)
            .setTitle(R.string.hak5_revoke_gate)
            .setMessage(R.string.hak5_revoke_gate_message)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                Hak5AuthGate.revoke(this)
                Hak5ConfigStore.clearSecrets(this)
                tokenInput.setText("")
                refreshGateUi()
                Toast.makeText(this, R.string.hak5_revoke_done, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun saveSettings() {
        if (!Hak5AuthGate.isAcknowledged(this)) {
            Toast.makeText(this, R.string.hak5_gate_status_locked, Toast.LENGTH_SHORT).show()
            return
        }
        val host = hostInput.text?.toString()?.trim().orEmpty()
        if (host.isEmpty()) {
            Toast.makeText(this, R.string.hak5_host_required, Toast.LENGTH_SHORT).show()
            return
        }
        val port = portInput.text?.toString()?.toIntOrNull() ?: Hak5ConfigStore.DEFAULT_PORT
        Hak5ConfigStore.setHost(this, host)
        Hak5ConfigStore.setPort(this, port)
        val tokenText = tokenInput.text?.toString()
        // Only overwrite token when the user typed something new.
        if (!tokenText.isNullOrBlank()) {
            Hak5ConfigStore.setApiToken(this, tokenText)
            tokenInput.setText("")
            tokenInput.hint = getString(R.string.hak5_token_saved_hint)
        }
        Hak5AuditLog.log(this, event = "SETTINGS_SAVED", detail = "host=$host port=$port")
        Toast.makeText(this, R.string.hak5_settings_saved, Toast.LENGTH_SHORT).show()
    }

    private fun runConnectionCheck() {
        if (!Hak5AuthGate.isAcknowledged(this)) {
            Toast.makeText(this, R.string.hak5_gate_status_locked, Toast.LENGTH_SHORT).show()
            return
        }
        saveSettings()
        val baseUrl = Hak5ConfigStore.baseUrl(this)
        val token = Hak5ConfigStore.getApiToken(this)
        progress.visibility = View.VISIBLE
        checkButton.isEnabled = false
        statusDetail.text = getString(R.string.hak5_checking)

        executor.execute {
            val result = try {
                FirmwareProbe().connect(baseUrl, token)
            } catch (e: Exception) {
                ConnectResult(
                    discovery = DiscoveryResult(
                        reachable = false,
                        baseUrl = baseUrl,
                        errorMessage = e.message
                    ),
                    capabilities = CapabilityMap.unknown(false),
                    usedToken = !token.isNullOrBlank()
                )
            }
            runOnUiThread { applyConnectResult(result) }
        }
    }

    private fun applyConnectResult(result: ConnectResult) {
        progress.visibility = View.GONE
        checkButton.isEnabled = Hak5AuthGate.isAcknowledged(this)
        lastCapabilities = result.capabilities
        val now = System.currentTimeMillis()
        Hak5ConfigStore.setLastCheckedAt(this, now)
        Hak5ConfigStore.setLastReachable(this, result.discovery.reachable)
        Hak5ConfigStore.setLastFirmware(this, result.capabilities.firmwareLabel)
        Hak5ConfigStore.setLastCapabilitiesJson(this, result.capabilities.toSummaryJson())

        Hak5AuditLog.log(
            this,
            event = "CONNECT",
            detail = "reachable=${result.discovery.reachable} " +
                "status=${result.discovery.httpStatus} " +
                "hint=${result.discovery.identityHint} " +
                "err=${result.discovery.errorMessage} " +
                "caps=${result.capabilities.confirmedActions.size}",
            deviceId = result.discovery.baseUrl,
            firmware = result.capabilities.firmwareLabel,
            success = result.discovery.reachable
        )

        if (result.discovery.reachable) {
            statusReachable.text = getString(R.string.hak5_status_online)
        } else {
            statusReachable.text = getString(R.string.hak5_status_offline)
        }

        statusFirmware.text = when {
            !result.discovery.reachable -> getString(R.string.hak5_firmware_n_a)
            result.capabilities.limitedMode -> getString(R.string.hak5_firmware_unknown_limited)
            else -> getString(R.string.hak5_firmware_detected, result.capabilities.firmwareLabel)
        }

        val parts = mutableListOf<String>()
        parts.add(getString(R.string.hak5_status_last_checked, formatTime(now)))
        result.discovery.identityHint?.let { parts.add(it) }
        result.discovery.errorMessage?.let { parts.add(it) }
        if (result.capabilities.apiShapeConfirmed) {
            parts.add(
                getString(
                    R.string.hak5_caps_confirmed,
                    result.capabilities.confirmedActions.size
                )
            )
        } else if (result.discovery.reachable) {
            parts.add(getString(R.string.hak5_api_shape_unconfirmed))
        }
        statusDetail.text = parts.joinToString("\n")
    }

    /**
     * One row per Hak5 device (plan D4). The Pineapple row scrolls to its settings below;
     * planned devices say which phase brings them and open nothing. Every tap is logged
     * to the same audit log the Pineapple uses.
     */
    private fun renderDevices() {
        devicesContainer.removeAllViews()
        val pad = (12 * resources.displayMetrics.density).toInt()
        val gap = (6 * resources.displayMetrics.density).toInt()
        for (device in Hak5DeviceRegistry.devices) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad, pad, pad)
                setBackgroundColor(if (device.isOpenable) 0x2200BCD4 else 0x14FFFFFF)
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.bottomMargin = gap }
            }
            row.addView(TextView(this).apply {
                text = device.displayName
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            val state = if (device.isOpenable) {
                getString(R.string.hak5_device_ready)
            } else {
                getString(R.string.hak5_device_planned, device.phase)
            }
            val meta = listOfNotNull(
                state,
                device.addressLabel(),
                if (!device.canTransmit) getString(R.string.hak5_device_passive) else null
            ).joinToString("  ·  ")
            row.addView(TextView(this).apply {
                text = meta
                textSize = 12f
            })
            row.addView(TextView(this).apply {
                text = device.role
                textSize = 12f
                setPadding(0, gap / 2, 0, 0)
            })
            row.setOnClickListener { onDeviceTapped(device) }
            devicesContainer.addView(row)
        }
    }

    /** Plan H2: read-only look at USB Ethernet interfaces; never sends anything. */
    private fun runUsbScan() {
        if (!Hak5AuthGate.isAcknowledged(this)) return
        usbScanButton.isEnabled = false
        executor.execute {
            val matches = try {
                Hak5UsbNicClassifier.classifyAll(SysfsUsbNicReader().read())
            } catch (_: Exception) {
                emptyList()
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                usbScanButton.isEnabled = Hak5AuthGate.isAcknowledged(this)
                Hak5AuditLog.log(this, event = "HAK5_USB_SCAN", detail = "found=${matches.size}")
                matches.forEach {
                    Hak5AuditLog.log(this, event = "HAK5_USB_MATCH", detail = Hak5UsbNicClassifier.auditDetail(it))
                }
                captureIface = (matches.firstOrNull { it.guess == UsbNicGuess.LIKELY_PLUNDER_BUG } ?: matches.firstOrNull())
                    ?.snapshot?.name
                refreshCaptureUi()
                usbStatus.text = if (matches.isEmpty()) {
                    getString(R.string.hak5_usb_none)
                } else {
                    matches.joinToString("\n") { m ->
                        val id = m.usbIdLabel() ?: getString(R.string.hak5_usb_id_unknown)
                        when (m.guess) {
                            UsbNicGuess.LIKELY_PLUNDER_BUG -> getString(R.string.hak5_usb_likely_plunder, m.snapshot.name, id)
                            UsbNicGuess.LIKELY_LAN_TURTLE -> getString(R.string.hak5_usb_likely_turtle, m.snapshot.name, id)
                            UsbNicGuess.USB_ETHERNET -> getString(R.string.hak5_usb_plain, m.snapshot.name, id)
                        }
                    }
                }
            }
        }
    }

    // ---- Plunder Bug capture (plan H3) ------------------------------------------------------

    private fun refreshCaptureUi() {
        val gate = Hak5AuthGate.isAcknowledged(this)
        val running = capture.running
        captureStop.isEnabled = running != null
        captureStart.isEnabled = gate && running == null && captureIface != null
        captureStatus.text = when {
            running != null -> getString(R.string.hak5_capture_running, running.iface, running.file.name)
            captureIface != null -> getString(R.string.hak5_capture_ready, captureIface)
            else -> getString(R.string.hak5_capture_idle)
        }
        renderCaptureFiles()
    }

    private fun renderCaptureFiles() {
        captureFiles.removeAllViews()
        val running = capture.running?.file
        for (f in Hak5CaptureCommands.list(capturesDir).take(MAX_LISTED_CAPTURES)) {
            if (f == running) continue
            captureFiles.addView(TextView(this).apply {
                text = getString(R.string.hak5_capture_file_row, f.name, Formatter.formatShortFileSize(context, f.length()))
                textSize = 12f
                setPadding(0, 8, 0, 8)
                isClickable = true
                setOnClickListener {
                    pendingCopy = f
                    saveCopy.launch(f.name)
                }
            })
        }
    }

    private fun confirmCaptureStart() {
        val iface = captureIface ?: return
        if (!Hak5AuthGate.isAcknowledged(this)) return
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.hak5_capture_confirm_title, iface))
            .setMessage(R.string.hak5_capture_confirm_message)
            .setPositiveButton(R.string.hak5_capture_confirm_ok) { _, _ -> startCapture(iface) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun startCapture(iface: String) {
        captureStart.isEnabled = false
        executor.execute {
            val result = capture.start(iface)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                when (result) {
                    is Hak5CaptureController.StartResult.Started -> {
                        Hak5AuditLog.log(
                            this, event = "HAK5_CAPTURE_START",
                            detail = Hak5CaptureCommands.auditDetail(iface, result.running.file)
                        )
                        capHandler.postDelayed(capCheck, CAP_CHECK_MS)
                    }
                    is Hak5CaptureController.StartResult.Failed -> {
                        Hak5AuditLog.log(this, event = "HAK5_CAPTURE_FAILED", detail = "if=$iface")
                        Toast.makeText(this, getString(R.string.hak5_capture_failed, result.reason), Toast.LENGTH_LONG).show()
                    }
                }
                refreshCaptureUi()
            }
        }
    }

    private fun stopCapture() {
        captureStop.isEnabled = false
        capHandler.removeCallbacks(capCheck)
        executor.execute {
            val file = capture.stop()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (file != null) {
                    Hak5AuditLog.log(this, event = "HAK5_CAPTURE_STOP", detail = "file=${file.name}")
                    Toast.makeText(
                        this,
                        getString(R.string.hak5_capture_saved, file.name, Formatter.formatShortFileSize(this, file.length())),
                        Toast.LENGTH_LONG
                    ).show()
                }
                refreshCaptureUi()
            }
        }
    }

    // ---- Read-only SSH status: LAN Turtle (H4) and Packet Squirrel (H5) ---------------------

    private fun deviceName(panel: SshPanel): String = Hak5DeviceRegistry.byId(panel.deviceId)!!.displayName

    private fun panelAddress(panel: SshPanel): String =
        panel.host.text.toString().trim().ifEmpty { Hak5DeviceRegistry.byId(panel.deviceId)!!.defaultHost!! }

    private fun pinKey(panel: SshPanel, host: String) = "${panel.pinPrefix}:$host"

    private fun readSsh(panel: SshPanel, trustFingerprint: String? = null) {
        if (!Hak5AuthGate.isAcknowledged(this)) return
        val host = panelAddress(panel)
        if (!LanTurtleStatus.isValidHost(host)) {
            panel.result.text = getString(R.string.hak5_ssh_failed, deviceName(panel), "bad address")
            return
        }
        if (trustFingerprint != null) {
            sshPins.edit().putString(pinKey(panel, host), trustFingerprint).apply()
            Hak5AuditLog.log(this, event = "HAK5_${panel.auditTag}_KEY_TRUSTED", detail = "host=$host")
        }
        val pinned = sshPins.getString(pinKey(panel, host), null)
        val password = panel.password.text.toString().toCharArray()
        panel.read.isEnabled = false
        panel.result.text = getString(R.string.hak5_turtle_reading)
        executor.execute {
            val result = LanTurtleClient(panel.commands).readStatus(host, 22, "root", password, pinned)
            password.fill('\u0000')
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                panel.read.isEnabled = Hak5AuthGate.isAcknowledged(this)
                showSshResult(panel, host, result)
            }
        }
    }

    private fun showSshResult(panel: SshPanel, host: String, result: LanTurtleClient.Result) {
        val name = deviceName(panel)
        when (result) {
            is LanTurtleClient.Result.NeedsTrust -> {
                panel.result.text = ""
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.hak5_ssh_trust_title, name))
                    .setMessage(getString(R.string.hak5_ssh_trust_message, host, result.fingerprint, name))
                    .setPositiveButton(R.string.hak5_turtle_trust_ok) { _, _ -> readSsh(panel, result.fingerprint) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
            is LanTurtleClient.Result.KeyChanged -> {
                Hak5AuditLog.log(this, event = "HAK5_${panel.auditTag}_KEY_CHANGED", detail = "host=$host")
                val title = getString(R.string.hak5_ssh_changed_title, name)
                panel.result.text = getString(R.string.hak5_ssh_failed, name, title)
                AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(getString(R.string.hak5_turtle_changed_message, host, result.pinned, result.seen))
                    .setNeutralButton(R.string.hak5_turtle_forget) { _, _ ->
                        sshPins.edit().remove(pinKey(panel, host)).apply()
                        Hak5AuditLog.log(this, event = "HAK5_${panel.auditTag}_KEY_FORGOTTEN", detail = "host=$host")
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
            is LanTurtleClient.Result.Failed -> {
                Hak5AuditLog.log(this, event = "HAK5_${panel.auditTag}_READ_FAILED", detail = "host=$host")
                panel.result.text = getString(R.string.hak5_ssh_failed, name, result.reason)
            }
            is LanTurtleClient.Result.Ok -> {
                Hak5AuditLog.log(this, event = "HAK5_${panel.auditTag}_READ", detail = "host=$host")
                val blocks = result.sections.map { (label, out) -> "$label\n${out.ifBlank { "-" }}" }.toMutableList()
                if (panel.showModules) {
                    val modules = if (result.modules.isEmpty()) getString(R.string.hak5_turtle_no_modules)
                    else result.modules.joinToString(", ")
                    blocks += "${getString(R.string.hak5_turtle_modules)}\n$modules"
                }
                panel.result.text = blocks.joinToString("\n\n")
            }
        }
    }

    /** Opens the Packet Squirrel's own web page in the browser. VictorSuite sends nothing itself. */
    private fun openSquirrelWeb() {
        if (!Hak5AuthGate.isAcknowledged(this)) return
        val host = panelAddress(squirrelPanel)
        if (!LanTurtleStatus.isValidHost(host)) return
        val url = LanTurtleStatus.webUrl(host)
        Hak5AuditLog.log(this, event = "HAK5_SQUIRREL_WEB_OPEN", detail = "host=$host")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.hak5_ssh_failed, deviceName(squirrelPanel), "no browser"), Toast.LENGTH_LONG).show()
        }
    }

    private fun onDeviceTapped(device: Hak5Device) {
        Hak5AuditLog.log(this, event = "HAK5_DEVICE_TAP", detail = Hak5DeviceRegistry.auditDetail(device))
        if (device.isOpenable) {
            when (device.id) {
                Hak5DeviceRegistry.PLUNDER_BUG -> usbScanButton.parent.requestChildFocus(usbScanButton, usbScanButton)
                Hak5DeviceRegistry.LAN_TURTLE -> turtleHost.requestFocus()
                Hak5DeviceRegistry.PACKET_SQUIRREL -> squirrelHost.requestFocus()
                else -> hostInput.requestFocus()
            }
            return
        }
        Toast.makeText(
            this,
            getString(R.string.hak5_device_planned_toast, device.displayName, device.phase),
            Toast.LENGTH_LONG
        ).show()
    }

    // ---------------------------------------------------------------------------
    // Phase 2: authenticated session, runtime module listing, gated action exec.
    // ---------------------------------------------------------------------------

    private fun runLogin() {
        if (!Hak5AuthGate.isAcknowledged(this)) {
            Toast.makeText(this, R.string.hak5_gate_status_locked, Toast.LENGTH_SHORT).show()
            return
        }
        saveSettings()
        val token = Hak5ConfigStore.getApiToken(this)
        if (token.isNullOrBlank()) {
            Toast.makeText(this, R.string.hak5_login_need_token, Toast.LENGTH_LONG).show()
            return
        }
        val baseUrl = Hak5ConfigStore.baseUrl(this)
        progress.visibility = View.VISIBLE
        connectButton.isEnabled = false
        statusDetail.text = getString(R.string.hak5_connecting)

        executor.execute {
            val result = try {
                PineappleSession().login(baseUrl, token)
            } catch (e: Exception) {
                PineappleSession.LoginResult(
                    authenticated = false,
                    baseUrl = baseUrl,
                    capabilities = CapabilityMap.unknown(false),
                    status = PineappleSession.DeviceStatus(
                        reachable = false, apiShapeConfirmed = false, limitedMode = true
                    ),
                    errorMessage = e.message
                )
            }
            runOnUiThread { applyLoginResult(result) }
        }
    }

    private fun applyLoginResult(result: PineappleSession.LoginResult) {
        progress.visibility = View.GONE
        connectButton.isEnabled = Hak5AuthGate.isAcknowledged(this)
        lastCapabilities = result.capabilities
        val now = System.currentTimeMillis()
        Hak5ConfigStore.setLastCheckedAt(this, now)
        Hak5ConfigStore.setLastReachable(this, result.status.reachable)
        Hak5ConfigStore.setLastFirmware(this, result.capabilities.firmwareLabel)
        Hak5ConfigStore.setLastCapabilitiesJson(this, result.capabilities.toSummaryJson())

        Hak5AuditLog.log(
            this,
            event = "LOGIN",
            detail = "authenticated=${result.authenticated} " +
                "tokenRejected=${result.tokenRejected} " +
                "status=${result.httpStatus} " +
                "caps=${result.capabilities.confirmedActions.size} " +
                "err=${result.errorMessage}",
            deviceId = result.baseUrl,
            firmware = result.capabilities.firmwareLabel,
            success = result.authenticated
        )

        statusReachable.text = if (result.status.reachable) {
            getString(R.string.hak5_status_online)
        } else {
            getString(R.string.hak5_status_offline)
        }
        statusFirmware.text = when {
            !result.status.reachable -> getString(R.string.hak5_firmware_n_a)
            result.capabilities.limitedMode -> getString(R.string.hak5_firmware_unknown_limited)
            else -> getString(R.string.hak5_firmware_detected, result.capabilities.firmwareLabel)
        }
        statusDevice.text = getString(
            R.string.hak5_status_device,
            result.status.model ?: "—",
            result.status.version ?: "—"
        )

        if (result.authenticated) {
            PineappleSessionManager.start(result)
            statusDetail.text = getString(R.string.hak5_login_ok, result.capabilities.firmwareLabel)
            loadModules()
        } else {
            PineappleSessionManager.logout()
            val msg = if (result.tokenRejected) {
                getString(R.string.hak5_token_rejected)
            } else {
                getString(R.string.hak5_login_failed, result.errorMessage ?: "unknown")
            }
            statusDetail.text = msg
            renderModules(ModuleCatalog.limited(result.capabilities.firmwareLabel))
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }

    private fun loadModules() {
        val caps = lastCapabilities ?: return
        val baseUrl = Hak5ConfigStore.baseUrl(this)
        val token = Hak5ConfigStore.getApiToken(this)
        progress.visibility = View.VISIBLE
        executor.execute {
            val catalog = try {
                PineappleModuleLister().list(baseUrl, token, caps)
            } catch (e: Exception) {
                ModuleCatalog.limited(caps.firmwareLabel)
            }
            runOnUiThread {
                progress.visibility = View.GONE
                PineappleSessionManager.updateCatalog(catalog)
                renderModules(catalog)
            }
        }
    }

    private fun renderModules(catalog: ModuleCatalog) {
        modulesContainer.removeAllViews()
        if (catalog.isEmpty) {
            modulesEmpty.visibility = View.VISIBLE
            modulesEmpty.text = if (catalog.limited) {
                getString(R.string.hak5_modules_limited)
            } else {
                getString(R.string.hak5_modules_none)
            }
            return
        }
        modulesEmpty.visibility = View.GONE
        for (module in catalog.modules) {
            val header = TextView(this).apply {
                text = module.displayName
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, 16, 0, 4)
            }
            modulesContainer.addView(header)
            if (module.actions.isEmpty()) {
                val none = TextView(this).apply {
                    text = getString(R.string.hak5_module_no_actions)
                    textSize = 12f
                }
                modulesContainer.addView(none)
                continue
            }
            for (action in module.actions) {
                val btn = Button(this).apply {
                    text = "${action.action}  [${severityLabel(action.severity)}]"
                    setOnClickListener { onActionTapped(module, action) }
                }
                modulesContainer.addView(btn)
            }
        }
    }

    private fun severityLabel(severity: Hak5ActionSeverity): String = when (severity) {
        Hak5ActionSeverity.READ_ONLY -> getString(R.string.hak5_severity_read)
        Hak5ActionSeverity.CONFIG -> getString(R.string.hak5_severity_config)
        Hak5ActionSeverity.POTENTIALLY_INVASIVE -> getString(R.string.hak5_severity_invasive)
    }

    private fun onActionTapped(module: PineappleModule, action: ModuleActionInfo) {
        val pending = action.toPendingAction(module.name)
        if (action.severity == Hak5ActionSeverity.READ_ONLY) {
            // Read-only still requires the authorized-use gate, but not an extra confirm.
            executeAction(module, action, pending, userConfirmed = true)
        } else {
            showActionConfirm(module, action, pending)
        }
    }

    private fun showActionConfirm(
        module: PineappleModule,
        action: ModuleActionInfo,
        pending: Hak5PendingAction
    ) {
        val base = getString(
            R.string.hak5_confirm_action_message,
            pending.title,
            severityLabel(action.severity)
        )
        val message = if (action.severity == Hak5ActionSeverity.POTENTIALLY_INVASIVE) {
            base + System.lineSeparator() + System.lineSeparator() + getString(R.string.hak5_confirm_invasive_warning)
        } else {
            base
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.hak5_confirm_action_title)
            .setMessage(message)
            .setPositiveButton(R.string.hak5_confirm_run) { _, _ ->
                executeAction(module, action, pending, userConfirmed = true)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun executeAction(
        module: PineappleModule,
        action: ModuleActionInfo,
        pending: Hak5PendingAction,
        userConfirmed: Boolean
    ) {
        val caps = lastCapabilities
        val baseUrl = Hak5ConfigStore.baseUrl(this)
        val token = Hak5ConfigStore.getApiToken(this)
        val authorized = Hak5AuthGate.isAcknowledged(this)
        val request = PineappleApiRequest(
            module = module.name,
            action = action.action,
            apiToken = token
        )
        progress.visibility = View.VISIBLE
        statusDetail.text = getString(R.string.hak5_running)
        executor.execute {
            val runner = PineappleActionRunner(PineappleClient()) { entry ->
                Hak5CommandLog.append(this, entry)
            }
            val outcome = try {
                runner.run(baseUrl, token, pending, request, authorized, caps, userConfirmed)
            } catch (e: Exception) {
                PineappleActionRunner.ActionOutcome(
                    executed = false, blocked = false, errorMessage = e.message
                )
            }
            runOnUiThread {
                progress.visibility = View.GONE
                val msg = when {
                    outcome.blocked -> getString(R.string.hak5_action_blocked, outcome.blockReason ?: "")
                    outcome.executed -> getString(R.string.hak5_action_executed, outcome.httpStatus?.toString() ?: "?")
                    else -> getString(R.string.hak5_action_failed, outcome.errorMessage ?: "unknown")
                }
                statusDetail.text = msg
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun formatTime(epochMs: Long): String {
        if (epochMs <= 0L) return "—"
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(epochMs))
    }

    private companion object {
        const val CAP_CHECK_MS = 5_000L
        const val MAX_LISTED_CAPTURES = 20
    }
}
