package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String?,
    val notes: String?
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val info: AppUpdateInfo) : UpdateUiState
    data class Downloading(val percent: Int, val downloadedBytes: Long, val totalBytes: Long) : UpdateUiState
    data object Verifying : UpdateUiState
    data class NeedsInstallPermission(val apkFile: File) : UpdateUiState
    data class ReadyToInstall(val apkFile: File) : UpdateUiState
    data class Error(val message: String, val lastInfo: AppUpdateInfo? = null) : UpdateUiState
}

class AppUpdater(private val context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var pendingInstallFile: File? = null

    fun checkForUpdate(manual: Boolean, onUpToDate: ((String) -> Unit)? = null) {
        if (activeJob?.isActive == true) return
        if (manual) {
            _state.value = UpdateUiState.Checking
        }
        activeJob = scope.launch(Dispatchers.IO) {
            try {
                val info = fetchLatestManifest()
                val installedCode = currentVersionCode()
                if (info.versionCode > installedCode) {
                    _state.value = UpdateUiState.Available(info)
                } else {
                    if (manual) {
                        _state.value = UpdateUiState.Idle
                        scope.launch {
                            onUpToDate?.invoke(BuildConfig.VERSION_NAME)
                        }
                    } else {
                        _state.value = UpdateUiState.Idle
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Throwable) {
                if (manual) {
                    _state.value = UpdateUiState.Error(
                        message = e.message ?: "Tidak dapat terhubung ke GitHub Releases."
                    )
                } else {
                    _state.value = UpdateUiState.Idle
                }
            }
        }
    }

    fun startDownload(info: AppUpdateInfo) {
        if (activeJob?.isActive == true) return
        val parsed = runCatching { Uri.parse(info.apkUrl) }.getOrNull()
        if (!isAllowedDownloadUri(parsed)) {
            _state.value = UpdateUiState.Error("Alamat unduhan tidak diizinkan.", info)
            return
        }
        if (info.versionCode.toLong() <= currentVersionCode()) {
            _state.value = UpdateUiState.Error("Versi APK tidak lebih baru dari versi terpasang.")
            return
        }

        val updateDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        val partialFile = File(updateDir, "KasirSebring-update.apk.part")
        val finalFile = File(updateDir, "KasirSebring-update.apk")
        partialFile.delete()
        finalFile.delete()
        pendingInstallFile = null

        _state.value = UpdateUiState.Downloading(percent = 0, downloadedBytes = 0L, totalBytes = -1L)

        activeJob = scope.launch(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = openConnectionWithRedirects(info.apkUrl)
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    error("Server mengembalikan HTTP $responseCode")
                }
                val totalBytes = connection.contentLengthLong
                if (totalBytes in 0 until MIN_APK_BYTES) {
                    error("Ukuran file APK tidak valid.")
                }

                connection.inputStream.buffered().use { input ->
                    partialFile.outputStream().buffered().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var downloaded = 0L
                        var lastPercent = -1
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val percent = if (totalBytes > 0) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }
                            if (percent != lastPercent) {
                                lastPercent = percent
                                _state.value = UpdateUiState.Downloading(percent, downloaded, totalBytes)
                            }
                        }
                    }
                }

                if (!isActive) throw CancellationException("Cancelled")
                if (partialFile.length() < MIN_APK_BYTES) error("APK yang diunduh terlalu kecil.")
                if (!hasZipHeader(partialFile)) error("File yang diunduh bukan APK yang valid.")
                if (!partialFile.renameTo(finalFile)) {
                    partialFile.copyTo(finalFile, overwrite = true)
                    partialFile.delete()
                }

                _state.value = UpdateUiState.Verifying
                verifyApk(finalFile, info)
                pendingInstallFile = finalFile

                if (canInstallPackages()) {
                    _state.value = UpdateUiState.ReadyToInstall(finalFile)
                    launchInstaller(finalFile)
                } else {
                    _state.value = UpdateUiState.NeedsInstallPermission(finalFile)
                }
            } catch (ce: CancellationException) {
                partialFile.delete()
                finalFile.delete()
                _state.value = UpdateUiState.Idle
                throw ce
            } catch (e: Throwable) {
                partialFile.delete()
                finalFile.delete()
                pendingInstallFile = null
                _state.value = UpdateUiState.Error(
                    message = e.message ?: "Gagal mengunduh atau memverifikasi pembaruan.",
                    lastInfo = info
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    fun resumePendingInstallIfPermitted() {
        val file = pendingInstallFile ?: return
        if (!file.exists()) {
            pendingInstallFile = null
            if (_state.value is UpdateUiState.NeedsInstallPermission ||
                _state.value is UpdateUiState.ReadyToInstall
            ) {
                _state.value = UpdateUiState.Idle
            }
            return
        }
        if (_state.value is UpdateUiState.NeedsInstallPermission && canInstallPackages()) {
            _state.value = UpdateUiState.ReadyToInstall(file)
            launchInstaller(file)
        }
    }

    fun openInstallPermissionSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${appContext.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }.onFailure {
            _state.value = UpdateUiState.Error(
                "Buka Pengaturan > Aplikasi > Kasir Sebring > Instal aplikasi tidak dikenal."
            )
        }
    }

    fun triggerInstallerFromState() {
        val file = pendingInstallFile ?: return
        if (file.exists()) {
            launchInstaller(file)
        }
    }

    fun dismiss() {
        activeJob?.cancel()
        activeJob = null
        _state.value = UpdateUiState.Idle
    }

    private fun launchInstaller(file: File) {
        scope.launch {
            runCatching {
                val uri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, APK_MIME)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            }.onFailure { error ->
                _state.value = UpdateUiState.Error(
                    "Installer Android tidak dapat dibuka: ${error.message ?: "unknown error"}"
                )
            }
        }
    }

    private fun fetchLatestManifest(): AppUpdateInfo {
        val connection = openConnectionWithRedirects(VERSION_MANIFEST_URL)
        try {
            val code = connection.responseCode
            if (code == 404) {
                error("Belum ada rilis APK di GitHub Releases.")
            }
            if (code !in 200..299) {
                error("Gagal cek update (HTTP $code).")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val versionCode = json.optInt("versionCode", 0)
            val versionName = json.optString("versionName", "")
            val apkUrl = json.optString("apkUrl", LATEST_APK_FALLBACK_URL)
            val sha256 = json.optString("sha256", "").takeIf { it.isNotBlank() }
            val notes = json.optString("notes", "").takeIf { it.isNotBlank() }
            if (versionCode <= 0 || versionName.isBlank()) {
                error("Metadata versi dari server tidak valid.")
            }
            return AppUpdateInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                sha256 = sha256,
                notes = notes
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnectionWithRedirects(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS + 1) {
            val uri = runCatching { Uri.parse(currentUrl) }.getOrNull()
            if (!isAllowedDownloadUri(uri)) {
                error("URL tujuan tidak diizinkan.")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "KasirSebring-Updater/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/json,application/vnd.android.package-archive,application/octet-stream,*/*")
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) error("Redirect tanpa alamat tujuan.")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        error("Terlalu banyak pengalihan URL.")
    }

    private fun verifyApk(file: File, info: AppUpdateInfo) {
        if (!info.sha256.isNullOrBlank()) {
            val actualSha = calculateFileSha256(file)
            if (!actualSha.equals(info.sha256.trim(), ignoreCase = true)) {
                error("Checksum SHA-256 APK tidak cocok (file unduhan rusak).")
            }
        }
        val archive = packageInfoForArchive(file)
            ?: error("Android tidak dapat membaca file APK.")
        if (archive.packageName != appContext.packageName) {
            error("Package APK tidak cocok: ${archive.packageName}")
        }
        val archiveCode = versionCodeOf(archive)
        if (archiveCode != info.versionCode.toLong()) {
            error("Version code APK ($archiveCode) tidak sesuai metadata (${info.versionCode}).")
        }
        if (archiveCode <= currentVersionCode()) {
            error("APK yang diunduh bukan versi lebih baru.")
        }
        val installedSigners = signerDigests(installedPackageInfo())
        val archiveSigners = signerDigests(archive)
        if (installedSigners.isNotEmpty() && archiveSigners.isNotEmpty() && installedSigners != archiveSigners) {
            error("Tanda tangan APK tidak cocok dengan aplikasi terpasang. Uninstall versi lama terlebih dahulu bila sebelumnya di-install dari sumber lain.")
        }
    }

    private fun canInstallPackages(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            appContext.packageManager.canRequestPackageInstalls()
    }

    private fun calculateFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
    }

    @Suppress("DEPRECATION")
    private fun packageInfoForArchive(file: File): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return appContext.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
    }

    @Suppress("DEPRECATION")
    private fun installedPackageInfo(): PackageInfo {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return appContext.packageManager.getPackageInfo(appContext.packageName, flags)
    }

    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            signingInfo.apkContentsSigners.takeIf { it.isNotEmpty() }
                ?: signingInfo.signingCertificateHistory
        } else {
            info.signatures ?: emptyArray()
        }
        return signatures.map { sig ->
            MessageDigest.getInstance("SHA-256")
                .digest(sig.toByteArray())
                .joinToString("") { "%02x".format(Locale.US, it) }
        }.toSet()
    }

    @Suppress("DEPRECATION")
    private fun currentVersionCode(): Long {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        return versionCodeOf(info)
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }

    private fun hasZipHeader(file: File): Boolean {
        if (file.length() < 4) return false
        return file.inputStream().use { input ->
            val header = ByteArray(4)
            input.read(header) == 4 && header[0] == 0x50.toByte() && header[1] == 0x4b.toByte()
        }
    }

    private fun isAllowedDownloadUri(uri: Uri?): Boolean {
        if (uri?.scheme != "https") return false
        val host = uri.host?.lowercase(Locale.US) ?: return false
        return host == "github.com" ||
            host.endsWith(".github.com") ||
            host == "githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    companion object {
        private const val APK_MIME = "application/vnd.android.package-archive"
        private const val MIN_APK_BYTES = 1_000_000L
        private const val MAX_REDIRECTS = 5
        private const val VERSION_MANIFEST_URL =
            "https://github.com/suhaimitoamy/Aplikasi-kasir/releases/latest/download/version.json"
        private const val LATEST_APK_FALLBACK_URL =
            "https://github.com/suhaimitoamy/Aplikasi-kasir/releases/latest/download/Kasir-Sebring-latest.apk"
    }
}
