package lk.sihela.keyboard.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lk.sihela.keyboard.Prefs
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Checks GitHub for a newer release, downloads its APK, checks the SHA-256 published next to
 * it and hands it to Android's package installer. This is the only network use in the app,
 * and it can be switched off. The keyboard itself never goes online.
 */
object Updater {
    const val REPO = "ruchira-edirisinghe/sihela-keyboard"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases"
    private const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"
    /** Automatic checks run at most this often, so returning from system settings doesn't re-check. */
    private const val AUTO_INTERVAL_MS = 2 * 60 * 1000L
    private const val MAX_APK_BYTES = 100L * 1024 * 1024
    private const val MAX_JSON_BYTES = 1024 * 1024
    private const val SIGNED_BY_SOMEONE_ELSE =
        "This download isn't signed by the developer of සිhela, so it wasn't installed. Please don't uninstall " +
            "the app to get around this. Check the release page or try again later."

    class Release(
        val version: String,
        val title: String,
        val notes: String,
        val apkUrl: String?,
        val apkSize: Long,
        val shaUrl: String?,
        val pageUrl: String,
    )

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class UpToDate(val checkedAt: Long) : State
        data class Available(val release: Release) : State
        data class Downloading(val release: Release, val progress: Float) : State
        data class ReadyToInstall(val release: Release, val file: File) : State
        data class Installing(val release: Release) : State
        data class Failed(val message: String, val release: Release?) : State
    }

    var state: State by mutableStateOf(State.Idle)
        private set

    /** The newest release seen, kept while downloading or after an error, for the home card. */
    val available: Release?
        get() = when (val s = state) {
            is State.Available -> s.release
            is State.Downloading -> s.release
            is State.ReadyToInstall -> s.release
            is State.Installing -> s.release
            is State.Failed -> s.release
            else -> null
        }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    fun currentVersion(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"

    /** Called whenever the app opens. Checks if the user allows it and the last check is not too recent. */
    fun autoCheck(ctx: Context) {
        val prefs = Prefs(ctx)
        if (!prefs.autoUpdateCheck) return
        if (state is State.Checking || state is State.Downloading || state is State.Installing || state is State.ReadyToInstall) return
        if (System.currentTimeMillis() - prefs.lastUpdateCheck < AUTO_INTERVAL_MS) return
        check(ctx)
    }

    fun check(ctx: Context) {
        val app = ctx.applicationContext
        if (job?.isActive == true) return
        state = State.Checking
        job = scope.launch {
            state = try {
                val release = withContext(Dispatchers.IO) { fetchLatest() }
                Prefs(app).lastUpdateCheck = System.currentTimeMillis()
                if (isNewer(release.version, currentVersion(app))) State.Available(release)
                else State.UpToDate(System.currentTimeMillis())
            } catch (e: IOException) {
                State.Failed("Couldn't reach GitHub. Check your internet connection and try again.", null)
            } catch (e: Exception) {
                State.Failed("Couldn't read the update information from GitHub.", null)
            }
        }
    }

    fun dismiss() {
        if (state is State.Available || state is State.Failed) state = State.Idle
    }

    fun download(ctx: Context, release: Release) {
        val app = ctx.applicationContext
        val url = release.apkUrl
        if (url == null) {
            state = State.Failed("This release has no APK to download. Open the release page instead.", release)
            return
        }
        if (job?.isActive == true) return
        state = State.Downloading(release, 0f)
        job = scope.launch {
            state = try {
                val file = withContext(Dispatchers.IO) {
                    val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                    dir.listFiles()?.forEach { it.delete() }
                    val out = File(dir, "sihela-${release.version}.apk")
                    fetchFile(url, out, release.apkSize) { p -> scope.launch { state = State.Downloading(release, p) } }
                    val sha = release.shaUrl ?: run {
                        out.delete()
                        throw SecurityException("This release has no checksum file, so the download can't be checked. Try again later.")
                    }
                    verify(out, sha)
                    checkSigner(app, out)
                    out
                }
                State.ReadyToInstall(release, file)
            } catch (e: SecurityException) {
                State.Failed(e.message ?: "The download didn't match its checksum.", release)
            } catch (e: Exception) {
                State.Failed("The download stopped. Check your connection and try again.", release)
            }
        }
    }

    /** Android asks once whether this app may install updates. */
    fun canInstall(ctx: Context): Boolean = ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(ctx: Context) {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun install(ctx: Context, release: Release, file: File) {
        val app = ctx.applicationContext
        state = State.Installing(release)
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val installer = app.packageManager.packageInstaller
                    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                    params.setAppPackageName(app.packageName)
                    if (Build.VERSION.SDK_INT >= 31) {
                        params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                    }
                    val id = installer.createSession(params)
                    installer.openSession(id).use { session ->
                        session.openWrite("base.apk", 0, file.length()).use { out ->
                            file.inputStream().use { it.copyTo(out) }
                            session.fsync(out)
                        }
                        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                        val pending = PendingIntent.getBroadcast(
                            app, id, Intent(app, UpdateInstallReceiver::class.java).setPackage(app.packageName), flags,
                        )
                        session.commit(pending.intentSender)
                    }
                }
            } catch (e: Exception) {
                state = State.Failed("Android couldn't start the install. Try again, or download it from the release page.", release)
            }
        }
    }

    /** Called by [UpdateInstallReceiver] when the installer reports a result. */
    internal fun onInstallResult(success: Boolean, message: String?) {
        val release = available ?: return
        state = if (success) State.UpToDate(System.currentTimeMillis())
        else State.Failed(message ?: "The update wasn't installed.", release)
    }

    internal fun onInstallCancelled() {
        val s = state
        if (s is State.Installing) state = State.Available(s.release)
    }

    // ---------------------------------------------------------------- network

    /** Only GitHub, only over HTTPS (also after redirects, see [checkHost]). */
    private fun open(url: String): HttpURLConnection {
        val u = URL(url)
        if (u.protocol != "https" || !trustedHost(u.host)) throw IOException("Untrusted address")
        return (u.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "sihela-keyboard-updater")
        }
    }

    private fun trustedHost(host: String): Boolean =
        host == "github.com" || host == "api.github.com" || host.endsWith(".githubusercontent.com")

    /** Call after the response code: the final URL, after redirects, must still be GitHub over HTTPS. */
    private fun checkHost(conn: HttpURLConnection) {
        if (conn.url.protocol != "https" || !trustedHost(conn.url.host)) throw IOException("Redirected away from GitHub")
    }

    private fun readLimited(conn: HttpURLConnection, max: Int): String {
        val bytes = conn.inputStream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > max) throw IOException("Response too large")
            }
            out.toByteArray()
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun fetchLatest(): Release {
        val conn = open(LATEST_API)
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            checkHost(conn)
            val json = JSONObject(readLimited(conn, MAX_JSON_BYTES))
            val tag = json.getString("tag_name")
            var apk: String? = null
            var size = 0L
            var sha: String? = null
            val assets = json.optJSONArray("assets")
            for (i in 0 until (assets?.length() ?: 0)) {
                val a = assets!!.getJSONObject(i)
                val name = a.getString("name")
                val link = a.getString("browser_download_url")
                when {
                    name.endsWith(".apk") -> { apk = link; size = a.optLong("size") }
                    name.endsWith(".apk.sha256") -> sha = link
                }
            }
            return Release(
                version = tag.removePrefix("v"),
                title = json.optString("name").ifBlank { tag },
                notes = plainNotes(json.optString("body")),
                apkUrl = apk,
                apkSize = size,
                shaUrl = sha,
                pageUrl = json.optString("html_url").ifBlank { RELEASES_PAGE },
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchFile(url: String, out: File, expected: Long, onProgress: (Float) -> Unit) {
        val conn = open(url)
        try {
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            checkHost(conn)
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: expected
            if (total > MAX_APK_BYTES) throw IOException("Download too large")
            var done = 0L
            var lastReport = 0L
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (done > MAX_APK_BYTES) throw IOException("Download too large")
                        if (total > 0 && done - lastReport > 96 * 1024) {
                            lastReport = done
                            onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (expected > 0 && done != expected) throw IOException("Incomplete download")
            onProgress(1f)
        } finally {
            conn.disconnect()
        }
    }

    private fun verify(file: File, shaUrl: String) {
        val conn = open(shaUrl)
        val expected = try {
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            checkHost(conn)
            readLimited(conn, 4096).trim().split(Regex("\\s+")).first().lowercase()
        } finally {
            conn.disconnect()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (actual != expected) {
            file.delete()
            throw SecurityException("The download didn't match its published checksum, so it was deleted. Try again later.")
        }
    }

    /**
     * The checksum only proves the file arrived intact; it comes from the same place as the APK.
     * What proves who made it is the signature: it must be this app, signed with the same key
     * as the copy that is installed now, and newer. Anything else is deleted, not installed.
     */
    private fun checkSigner(ctx: Context, apk: File) {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(apk.path, flags)
        val installed = pm.getPackageInfo(ctx.packageName, flags)
        val ok = archive != null && archive.packageName == ctx.packageName &&
            longVersion(archive) > longVersion(installed) &&
            signers(archive).let { it.isNotEmpty() && it == signers(installed) }
        if (!ok) {
            apk.delete()
            throw SecurityException(SIGNED_BY_SOMEONE_ELSE)
        }
    }

    private fun longVersion(p: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()

    private fun signers(p: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val info = p.signingInfo ?: return emptySet()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION") p.signatures
        } ?: return emptySet()
        val md = MessageDigest.getInstance("SHA-256")
        return sigs.map { s -> md.digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
    }

    // ---------------------------------------------------------------- helpers

    /** True when [latest] is a higher version than [current] ("1.10.0" > "1.9.2"). */
    fun isNewer(latest: String, current: String): Boolean {
        fun core(v: String) = v.removePrefix("v").substringBefore('+')
        fun numbers(v: String) = core(v).substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = numbers(latest)
        val b = numbers(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        // Same numbers: a release beats a pre-release of it ("1.4.0" > "1.4.0-beta.2").
        return !core(latest).contains('-') && core(current).contains('-')
    }

    /** Release notes are Markdown with images and code blocks; keep readable text only. */
    fun plainNotes(md: String): String {
        val out = StringBuilder()
        var inCode = false
        for (raw in md.lines()) {
            val line = raw.trimEnd()
            if (line.trimStart().startsWith("```")) { inCode = !inCode; continue }
            if (inCode) continue
            if (line.contains("<img") || line.trimStart().startsWith("<")) continue
            var t = line
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
                .replace(Regex("`([^`]*)`"), "$1")
                .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
                .replace(Regex("^\\s*[-*]\\s+"), "• ")
            if (t.isBlank() && out.endsWith("\n\n")) continue
            out.append(t).append('\n')
        }
        return out.toString().trim()
    }
}
