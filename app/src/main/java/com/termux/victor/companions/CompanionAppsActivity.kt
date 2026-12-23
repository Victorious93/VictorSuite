package com.termux.victor.companions

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.termux.R
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owner-controlled releases only. Nothing is silently installed. The app verifies
 * asset SHA-256, expected package ID, and required signing identity before offering
 * Android's normal installation prompt. No companion releases are assumed to exist.
 */
class CompanionAppsActivity : AppCompatActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val downloadActive = AtomicBoolean(false)
    private val cancelDownload = AtomicBoolean(false)
    private var returningFromPackageManager = false
    private val white = Color.rgb(238, 242, 249)
    private val muted = Color.rgb(170, 184, 203)
    private val panel = Color.rgb(26, 35, 51)
    private val gap by lazy { (12 * resources.displayMetrics.density).toInt() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Companion Apps"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(gap, gap, gap, gap)
            setBackgroundColor(Color.rgb(12, 17, 29))
        }
        val scroll = ScrollView(this).apply { addView(list) }
        setContentView(scroll)
        list.addView(text("Victorious Companion Apps", 22f, white))
        list.addView(text("Optional APKs. Downloads come only from the Victorious93 GitHub releases. Every installation requires your approval.", 13f, muted))
        val prefs = getSharedPreferences("victor_companion_releases", MODE_PRIVATE)
        list.addView(CheckBox(this).apply {
            text = "Include prereleases and nightly builds"
            textSize = 14f
            setTextColor(white)
            isChecked = prefs.getBoolean("include_prereleases", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("include_prereleases", checked).apply()
                // Clear stale download/release selections when changing the channel.
                recreate()
            }
        })
        val refreshers = mutableListOf<() -> Unit>()
        list.addView(button("Check all companion releases") {
            refreshers.forEach { refresh -> refresh() }
        })
        for (spec in CompanionCatalog.ALL) {
            if (spec.builtIn) addBuiltInCompanion(list, spec) else addCompanion(list, spec, refreshers)
        }
        // Check releases straight away so each card shows the latest version and whether
        // an install or update is available. This only reads GitHub's release list.
        refreshers.forEach { refresh -> refresh() }

        val tasker = section(list)
        tasker.addView(text("VictorTasker · DroidCommand-AI", 17f, white))
        tasker.addView(text("Automation lives inside DroidCommand-AI; there is no separate VictorTasker APK.", 13f, muted))
        tasker.addView(button("Open DroidCommand-AI") {
            val launch = packageManager.getLaunchIntentForPackage("ai.droidcommand.app")
            if (launch != null) {
                launch.action = "ai.droidcommand.app.action.OPEN_AUTOMATION"
                startActivity(launch)
            }
            else showMessage("DroidCommand-AI is not installed. Install it from your verified Victorious release.")
        })
    }


    private fun addBuiltInCompanion(list: LinearLayout, spec: CompanionSpec) {
        val card = section(list)
        card.addView(text(spec.displayName, 17f, white))
        card.addView(text(spec.summary, 13f, muted))
        card.addView(text("Built into VictorSuite. A separate APK is not required.", 12f, muted))
        if (spec.id == "styling") {
            card.addView(text("Open it from the terminal: long-press and choose Style. The in-app picker is used even if Termux:Styling or VictorStyling is installed.", 12f, muted))
        }
        if (spec.id == "api") {
            card.addView(text("Turn it on in VictorSuite settings (Termux:API, built in; off by default) and install the termux-api package for the shell commands. The in-app helper targets VictorSuite even if a leftover com.termux.api APK is installed.", 12f, muted))
        }
        if (spec.id == "widget") {
            card.addView(text("Add the VictorSuite widget from your launcher, or create a pinned shortcut. Scripts go in ~/.shortcuts, and ~/.shortcuts/tasks run in the background. If Termux:Widget or VictorWidget is also installed, both widgets can sit on the home screen; they belong to different packages.", 12f, muted))
        }
        val current = CompanionDetector.detect(spec, AndroidPackageLookup(this))
        if (current.state != CompanionState.NOT_INSTALLED) {
            val note = when {
                current.state == CompanionState.SIGNATURE_MISMATCH -> "A leftover ${current.packageId} is installed with a different signing key. It is unused."
                spec.inAppTakesPrecedence -> "A leftover ${current.packageId} is installed; the in-app feature is used instead."
                else -> "A leftover ${current.packageId} is also installed. Both can be used; they are separate apps."
            }
            card.addView(text(note, 12f, muted))
        }
    }

    private fun addCompanion(
        list: LinearLayout,
        spec: CompanionSpec,
        refreshers: MutableList<() -> Unit>,
    ) {
        val card = section(list)
        card.addView(text(spec.displayName, 17f, white))
        card.addView(text(spec.summary, 13f, muted))
        val current = CompanionDetector.detect(spec, AndroidPackageLookup(this))
        card.addView(text("Installed: " + when (current.state) {
            CompanionState.NOT_INSTALLED -> "No"
            CompanionState.READY -> current.versionName ?: "Yes (shared signature)"
            CompanionState.INSTALLED_STANDALONE -> current.versionName ?: "Yes"
            CompanionState.SIGNATURE_MISMATCH -> "Incompatible signing certificate"
        }, 12f, if (current.state == CompanionState.SIGNATURE_MISMATCH) Color.RED else muted))
        if (current.state == CompanionState.READY || current.state == CompanionState.INSTALLED_STANDALONE) {
            val packageId = current.packageId
            val launcher = packageId?.let { packageManager.getLaunchIntentForPackage(it) }
            if (launcher != null) {
                card.addView(button("Open installed app") { startActivity(launcher) })
            }
        }
        // For a standalone app, a first-install signer pin remains trusted even if
        // that app is later uninstalled. Resetting it requires an explicit warning.
        if (!spec.needsSharedUser) {
            val prefs = getSharedPreferences("victor_companion_signers", MODE_PRIVATE)
            prefs.getString("signer_" + spec.id, null)?.let { pinned ->
                card.addView(text("Pinned APK signing certificate SHA-256: " + pinned, 11f, muted))
                card.addView(button("Forget signer pin") {
                    AlertDialog.Builder(this)
                        .setTitle("Forget trusted signer?")
                        .setMessage(
                            "Only do this after independently verifying the replacement certificate. " +
                                "Android will still reject signature-mismatched updates to installed apps.",
                        )
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton("Forget") { _, _ ->
                            prefs.edit().remove("signer_" + spec.id).apply()
                            recreate()
                        }
                        .show()
                })
            }
        }
        // Uninstall is always mediated by Android's system confirmation, including
        // for installed companions whose certificate is incompatible with VictorSuite.
        current.packageId?.let { packageId ->
            card.addView(button("Uninstall via Android") {
                requestUninstall(packageId, spec.displayName)
            })
        }

        val status = text("Release not checked", 12f, muted)
        card.addView(status)
        var latest: CompanionRelease? = null
        val install = button("Install verified APK") { }
        install.isEnabled = false
        install.visibility = View.GONE
        val cancel = button("Cancel download") {
            cancelDownload.set(true)
            status.text = "Cancel requested…"
        }
        cancel.isEnabled = false
        val download = button(if (current.packageId == null) "Install" else "Update") {
            latest?.let { chooseAsset(spec, it, install, cancel, status) }
        }
        download.isEnabled = false
        val refresh = {
            latest = null
            download.isEnabled = false
            status.text = "Checking GitHub releases…"
            val includePrereleases = getSharedPreferences("victor_companion_releases", MODE_PRIVATE)
                .getBoolean("include_prereleases", false)
            worker.execute {
                val fetched = runCatching { latestRelease(spec, includePrereleases) }
                ui {
                    fetched.fold(
                        onSuccess = { lookup ->
                            val release = lookup.release
                            latest = release
                            download.isEnabled = release != null
                            val latestVersion = release?.let { CompanionReleasePolicy.versionFromTag(spec, it.tag) }
                            val installedVersion: String? = current.versionName
                            val compare: Int? = if (latestVersion != null && installedVersion != null) {
                                CompanionReleasePolicy.compareVersions(latestVersion, installedVersion)
                            } else null
                            val latestLabel = latestVersion ?: release?.tag ?: ""
                            if (release != null && current.packageId != null) {
                                download.text = if (compare != null && compare <= 0) "Reinstall" else "Update"
                            }
                            status.text = when {
                                release == null && lookup.prereleaseOnly ->
                                    "Only a test build (prerelease) is out. Tick \"Include prereleases\" above to see it."
                                release == null -> "Not released yet. No published release with a verified APK."
                                current.packageId == null -> "Latest: " + latestLabel + ". Not installed."
                                compare == null ->
                                    "Latest: " + latestLabel + ". Installed: " + (installedVersion ?: "unknown") + "."
                                (compare ?: 0) > 0 -> "Update available: " + latestLabel + " (installed " + installedVersion + ")."
                                else -> "Up to date: " + installedVersion + "."
                            }
                        },
                        onFailure = {
                            status.text = "Release check failed: " + (it.message ?: "unavailable")
                        }
                    )
                }
            }
        }
        refreshers.add(refresh)
        card.addView(button("Check releases") { refresh() })
        card.addView(download)
        card.addView(cancel)
        card.addView(install)
        card.addView(button("View source repository") {
            openTrustedUrl("https://github.com/" + spec.forkRepo)
        })
    }

    private fun chooseAsset(
        spec: CompanionSpec,
        release: CompanionRelease,
        install: Button,
        cancel: Button,
        status: TextView,
    ) {
        val names = release.assets.map { it.name + " (" + (it.size / (1024 * 1024)) + " MB)" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(spec.displayName + " · " + release.tag)
            .setItems(names) { _, which -> startDownload(spec, release.assets[which], install, cancel, status) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun startDownload(
        spec: CompanionSpec,
        asset: VerifiedReleaseAsset,
        install: Button,
        cancel: Button,
        status: TextView,
    ) {
        if (!downloadActive.compareAndSet(false, true)) {
            status.text = "Another download is already running."
            return
        }
        cancelDownload.set(false)
        cancel.isEnabled = true
        install.isEnabled = false
        status.text = "Downloading " + asset.name + "…"
        worker.execute {
            var previousPercent = -1
            val result = runCatching {
                downloadAndValidate(spec, asset) { done ->
                    val percent = (done * 100L / asset.size).toInt()
                    if (percent >= previousPercent + 5 || percent == 100) {
                        previousPercent = percent
                        ui { status.text = "Downloading " + asset.name + ": " + percent + "%" }
                    }
                }
            }
            downloadActive.set(false)
            ui {
                cancel.isEnabled = false
                result.fold(
                    onSuccess = { apk ->
                        status.text = "Verified " + asset.name + " (checksum and signer). Android will ask before installing."
                        install.setOnClickListener { prepareInstall(spec, apk) }
                        install.isEnabled = true
                        install.visibility = View.VISIBLE
                        prepareInstall(spec, apk)
                    },
                    onFailure = {
                        status.text = "Download rejected: " + (it.message ?: "unknown error")
                    }
                )
            }
        }
    }

    private data class CompanionRelease(val tag: String, val assets: List<VerifiedReleaseAsset>)

    /** The newest usable release, and whether a prerelease was skipped because the box is unticked. */
    private data class ReleaseLookup(val release: CompanionRelease?, val prereleaseOnly: Boolean)

    private fun latestRelease(spec: CompanionSpec, includePrereleases: Boolean): ReleaseLookup {
        val endpoint = "https://api.github.com/repos/" + spec.releaseRepo + "/releases?per_page=50"
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "VictorSuite-CompanionManager")
        try {
            if (connection.responseCode != 200) error("GitHub HTTP " + connection.responseCode)
            val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            var skippedPrerelease = false
            for (index in 0 until releases.length()) {
                val release = releases.getJSONObject(index)
                if (!CompanionReleasePolicy.tagBelongs(spec, release.optString("tag_name"))) continue
                val draft = release.optBoolean("draft", true)
                val prerelease = release.optBoolean("prerelease", false)
                if (!CompanionReleasePolicy.includesRelease(draft, prerelease, includePrereleases)) {
                    if (!draft && prerelease) skippedPrerelease = true
                    continue
                }
                val assets = release.optJSONArray("assets") ?: continue
                val selected = mutableListOf<VerifiedReleaseAsset>()
                for (a in 0 until assets.length()) {
                    val item = assets.getJSONObject(a)
                    CompanionReleasePolicy.validatedAsset(
                        spec,
                        item.optString("name"),
                        item.optString("browser_download_url"),
                        item.optString("digest").takeIf { it.isNotBlank() },
                        item.optLong("size"),
                        Build.SUPPORTED_ABIS.toSet(),
                    )?.let { selected.add(it) }
                }
                if (selected.isNotEmpty()) return ReleaseLookup(CompanionRelease(release.optString("tag_name"), selected), false)
            }
            return ReleaseLookup(null, skippedPrerelease)
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadAndValidate(
        spec: CompanionSpec,
        asset: VerifiedReleaseAsset,
        onProgress: (Long) -> Unit,
    ): File {
        val directory = File(filesDir, "companion-apks")
        check(directory.isDirectory || directory.mkdirs()) { "Unable to create download folder" }
        val temporary = File.createTempFile("companion-", ".part", directory)
        try {
            val url = URL(asset.url)
            check(url.protocol == "https" && url.host == "github.com") { "Untrusted release URL" }
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 16000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = true
            try {
                if (connection.responseCode != 200) error("Download HTTP " + connection.responseCode)
                val lastUrl = connection.url
                val host = lastUrl.host.lowercase()
                check(lastUrl.protocol == "https" &&
                    (host == "github.com" || host == "release-assets.githubusercontent.com" ||
                        host == "objects.githubusercontent.com")) { "Untrusted download redirect" }
                connection.inputStream.use { input ->
                    temporary.outputStream().use { output ->
                        CompanionStreamVerifier.copyAndVerify(
                            input,
                            output,
                            asset.size,
                            asset.sha256,
                            cancelled = { cancelDownload.get() },
                            onProgress = onProgress,
                        )
                    }
                }
                verifyApkIdentity(temporary, spec)
                val verified = File(directory, spec.id + "-" + asset.sha256 + ".apk")
                check(!verified.exists() || verified.delete()) { "Unable to replace old download" }
                check(temporary.renameTo(verified)) { "Unable to retain verified APK" }
                return verified
            } finally {
                connection.disconnect()
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private data class SigningCheck(val fingerprint: String, val installed: Boolean, val signedLikeSelf: Boolean)

    @Suppress("DEPRECATION")
    private fun verifyApkIdentity(apk: File, spec: CompanionSpec): SigningCheck {
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: error("Invalid Android APK")
        check(archive.packageName in spec.packageIds) { "Wrong Android package: " + archive.packageName }
        val received = signerCertificates(archive)
        check(received.isNotEmpty()) { "Missing APK signing identity" }
        val installed = try {
            packageManager.getPackageInfo(archive.packageName, flags)
        } catch (_: PackageManager.NameNotFoundException) { null }
        if (installed != null) {
            check(signerCertificates(installed) == received) { "Certificate differs from installed companion" }
        }
        val self = packageManager.getPackageInfo(packageName, flags)
        val signedLikeSelf = signerCertificates(self) == received
        if (spec.needsSharedUser) {
            check(archive.sharedUserId == self.sharedUserId && !self.sharedUserId.isNullOrBlank()) {
                "Companion must declare VictorSuite's shared Android user"
            }
            check(signedLikeSelf) { "Companion must use VictorSuite's signing certificate" }
        }
        val fingerprint = signingFingerprint(received)
        val pinned = getSharedPreferences("victor_companion_signers", MODE_PRIVATE)
            .getString("signer_" + spec.id, null)
        check(
            CompanionSignerPolicy.decide(pinned, fingerprint, installed != null, spec.needsSharedUser, signedLikeSelf) !=
                CompanionSignerDecision.REJECT_SIGNER_CHANGE
        ) { "Signing certificate differs from trusted signer. Review or reset the pin in Companion Apps." }
        return SigningCheck(fingerprint, installed != null, signedLikeSelf)
    }

    private fun signingFingerprint(signatures: Set<android.content.pm.Signature>): String =
        signatures.map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }.sorted().joinToString(",")

    @Suppress("DEPRECATION")
    private fun signerCertificates(info: android.content.pm.PackageInfo): Set<android.content.pm.Signature> {
        if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.let { signing ->
                val certs = if (signing.hasMultipleSigners()) {
                    signing.apkContentsSigners
                } else {
                    signing.signingCertificateHistory
                }
                return certs?.toSet().orEmpty()
            }
        }
        return info.signatures?.toSet().orEmpty()
    }

    private fun prepareInstall(spec: CompanionSpec, apk: File) {
        val check = runCatching { verifyApkIdentity(apk, spec) }.getOrElse {
            showMessage("Cannot trust APK: " + (it.message ?: "invalid signing identity"))
            return
        }
        val prefs = getSharedPreferences("victor_companion_signers", MODE_PRIVATE)
        val key = "signer_" + spec.id
        val decision = CompanionSignerPolicy.decide(
            prefs.getString(key, null),
            check.fingerprint,
            check.installed,
            spec.needsSharedUser,
            check.signedLikeSelf,
        )
        if (decision == CompanionSignerDecision.REJECT_SIGNER_CHANGE) {
            showMessage("Signing certificate changed. Installation is blocked.")
            return
        }
        if (decision == CompanionSignerDecision.REVIEW_FIRST_INSTALL) {
            AlertDialog.Builder(this)
                .setTitle("Trust " + spec.displayName + " signer?")
                .setMessage(
                    "This is the first standalone installation. Compare this signing certificate SHA-256 with a value " +
                        "published independently of the downloadable APK. If you cannot confirm it, cancel.\n\n" +
                        check.fingerprint + "\n\nTrusting it will pin this signer for future installations.",
                )
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Trust signer") { _, _ ->
                    if (!prefs.edit().putString(key, check.fingerprint).commit()) {
                        showMessage("Could not save signing certificate pin.")
                    } else {
                        requestInstall(apk)
                    }
                }
                .show()
        } else {
            if (prefs.getString(key, null) == null &&
                !prefs.edit().putString(key, check.fingerprint).commit()
            ) {
                showMessage("Could not save signing certificate pin.")
                return
            }
            requestInstall(apk)
        }
    }

    private fun requestInstall(apk: File) {
        val uri = FileProvider.getUriForFile(this, packageName + ".victor.companions.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            returningFromPackageManager = true
            startActivity(intent)
        } catch (e: Exception) {
            returningFromPackageManager = false
            showMessage("Android could not open the installer: " + (e.message ?: "no supported installer"))
        }
    }

    private fun requestUninstall(packageId: String, displayName: String) {
        AlertDialog.Builder(this)
            .setTitle("Uninstall " + displayName + "?")
            .setMessage("Android will ask for confirmation. Removing the app may delete its local data.")
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("Continue") { _, _ ->
                try {
                    returningFromPackageManager = true
                    startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + packageId)))
                } catch (e: Exception) {
                    returningFromPackageManager = false
                    showMessage("Android could not open uninstall: " + (e.message ?: "no supported handler"))
                }
            }
            .show()
    }

    private fun section(list: LinearLayout): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(gap, gap, gap, gap)
            setBackgroundColor(panel)
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = gap
            layoutParams = lp
        }
        list.addView(card)
        return card
    }

    private fun text(content: String, size: Float, color: Int) = TextView(this).apply {
        text = content
        textSize = size
        setTextColor(color)
        setPadding(0, 0, 0, gap / 2)
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setAllCaps(false)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, -2)
    }

    private fun ui(action: () -> Unit) {
        if (!isFinishing && !isDestroyed) runOnUiThread { if (!isFinishing && !isDestroyed) action() }
    }

    private fun openTrustedUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun showMessage(message: String) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton(android.R.string.ok, null).show()
    }

    override fun onResume() {
        super.onResume()
        if (returningFromPackageManager) {
            returningFromPackageManager = false
            recreate()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onDestroy() {
        cancelDownload.set(true)
        worker.shutdownNow()
        super.onDestroy()
    }
}
