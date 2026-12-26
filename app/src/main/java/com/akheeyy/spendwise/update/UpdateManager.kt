package com.akheeyy.spendwise.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Checks GitHub Releases for a newer Spend Wise, downloads its APK and verifies it
 * (same package, newer versionCode, same signing certificate) before offering install.
 * Works only against the public release repo and release (non-debug) builds.
 */
object UpdateManager {

    private const val OWNER = "Akheeyy-Spend-Wise"
    private const val REPO = "spendwise-android"
    private const val LATEST_URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

    data class RemoteRelease(
        val versionName: String,
        val apkUrl: String,
        val apkName: String,
        val notes: String
    )

    // ---------- Version comparison (pure, unit-tested) ----------

    fun compareVersions(a: String, b: String): Int {
        val pa = parseVersion(a)
        val pb = parseVersion(b)
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun parseVersion(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V")
            .split('.', '-', '_', '+')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    fun isNewer(remote: String, current: String): Boolean = compareVersions(remote, current) > 0

    // ---------- App info ----------

    fun currentVersionName(context: Context): String = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
    } catch (e: Exception) {
        "0.0.0"
    }

    fun isDebugVariant(context: Context): Boolean = context.packageName.endsWith(".debug")

    // ---------- GitHub check ----------

    suspend fun fetchLatest(): RemoteRelease? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "SpendWise-Android")
            }
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "")
            if (tag.isBlank()) return@withContext null
            val assets = json.optJSONArray("assets") ?: return@withContext null
            var fallbackUrl: String? = null
            var fallbackName: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "")
                if (!name.endsWith(".apk") || url.isBlank()) continue
                if (name.startsWith("SpendWise")) {
                    return@withContext RemoteRelease(tag, url, name, json.optString("body", ""))
                }
                if (fallbackUrl == null) { fallbackUrl = url; fallbackName = name }
            }
            if (fallbackUrl != null && fallbackName != null) {
                RemoteRelease(tag, fallbackUrl, fallbackName, json.optString("body", ""))
            } else null
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // ---------- Download ----------

    fun enqueueDownload(context: Context, remote: RemoteRelease): Pair<Long, File>? {
        return try {
            val safeName = remote.apkName.replace(" ", "_").ifBlank { "SpendWise-update.apk" }
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "updates")
                .apply { mkdirs() }
            val file = File(dir, safeName)
            if (file.exists()) file.delete()
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(remote.apkUrl)).apply {
                setTitle("Spend Wise ${remote.versionName.removePrefix("v")}")
                setDescription("Downloading update…")
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "updates/$safeName")
            }
            val id = dm.enqueue(request)
            id to file
        } catch (e: Exception) {
            null
        }
    }

    /** Returns (status, downloadedBytes to totalBytes). Null if the download is gone. status: DownloadManager constants. */
    fun queryDownload(context: Context, id: Long): Pair<Int, Pair<Long, Long>>? {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterById(id)
        dm.query(query).use { cursor ->
            if (cursor == null || !cursor.moveToFirst()) return null
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            return status to (downloaded to total)
        }
    }

    fun cancelDownload(context: Context, id: Long) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.remove(id)
    }

    // ---------- Verification + install ----------

    /** Returns an error message, or null when the downloaded APK is safe to install. */
    fun verifyDownloadedApk(context: Context, file: File): String? {
        val pm = context.packageManager
        val info = archiveInfo(pm, file) ?: return "The downloaded file is not a valid app."
        if (info.packageName != context.packageName) return "That file is for a different app — update cancelled."
        val current = signedPackageInfo(pm, context.packageName) ?: return "Couldn't verify this app's signature."
        if (info.longVersionCode <= current.longVersionCode) return "That version is not newer than this one."
        val newSigner = signerDigest(info) ?: return "Couldn't verify the update's signature."
        val ownSigner = signerDigest(current) ?: return "Couldn't verify this app's signature."
        if (newSigner != ownSigner) return "Signature mismatch — update blocked for safety."
        return null
    }

    fun canRequestInstalls(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(context: Context): Intent =
        Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun installIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /** Installed-package info WITH signing certificates (flag is required or signingInfo stays null). */
    private fun signedPackageInfo(pm: PackageManager, packageName: String): PackageInfo? =
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            }
        } catch (e: Exception) {
            null
        }

    private fun archiveInfo(pm: PackageManager, file: File): PackageInfo? =
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            }
        } catch (e: Exception) {
            null
        }

    private fun signerDigest(info: PackageInfo): String? {
        val sig = try {
            if (Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners?.firstOrNull()
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()
            }
        } catch (e: Exception) {
            null
        } ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
