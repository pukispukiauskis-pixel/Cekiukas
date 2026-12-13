package lt.cekiukas.app.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import lt.cekiukas.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class ApkInstallResult {
    data object InstallerLaunched : ApkInstallResult()
    data object PermissionRequired : ApkInstallResult()
    data class Error(val message: String) : ApkInstallResult()
}

class AppUpdateService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun checkForUpdate(
        installedVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Cekiukas-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error(
                        "Nepavyko patikrinti atnaujinimų (HTTP ${response.code})."
                    )
                }

                val root = json.parseToJsonElement(body).jsonObject
                val rawTag = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (rawTag.isBlank()) {
                    return@withContext UpdateCheckResult.Error("GitHub atsakymas neturi versijos žymos.")
                }

                val remoteVersion = rawTag.removePrefix("v").removePrefix("V").trim()
                val releaseNotes = root["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

                val assets = root["assets"]?.jsonArray.orEmpty()
                val apkAsset = assets
                    .map { it.jsonObject }
                    .firstOrNull { asset ->
                        val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        name.endsWith(".apk", ignoreCase = true)
                    }

                val downloadUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.contentOrNull.orEmpty()
                val fileName = apkAsset?.get("name")?.jsonPrimitive?.contentOrNull ?: "cekiukas-update.apk"
                val sizeBytes = apkAsset?.get("size")?.jsonPrimitive?.longOrNull ?: 0L

                if (isRemoteNewer(remoteVersion, installedVersion) && downloadUrl.isNotBlank()) {
                    UpdateCheckResult.UpdateAvailable(
                        AppReleaseInfo(
                            tagName = rawTag,
                            versionName = remoteVersion,
                            releaseNotes = releaseNotes.ifBlank { "Nauji patobulinimai ir klaidų pataisymai." },
                            apkDownloadUrl = downloadUrl,
                            apkFileName = fileName,
                            apkSizeBytes = sizeBytes
                        )
                    )
                } else {
                    UpdateCheckResult.UpToDate(installedVersion)
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                "Nepavyko susisiekti su GitHub: ${e.localizedMessage ?: "patikrinkite interneto ryšį"}"
            )
        }
    }

    suspend fun downloadApk(
        release: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
            val targetFile = File(updatesDir, "cekiukas_${release.versionName}.apk")
            if (targetFile.exists()) targetFile.delete()

            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "Cekiukas-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Nepavyko parsiųsti APK failo (HTTP ${response.code}).")
                }
                val responseBody = response.body ?: throw IllegalStateException("Tuščias atsakymas siunčiant APK.")
                val totalBytes = responseBody.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes

                responseBody.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }
            }
            targetFile
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openUnknownSourcesSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun launchApkInstaller(apkFile: File): ApkInstallResult {
        if (!apkFile.exists()) {
            return ApkInstallResult.Error("Parsiųstas APK failas nerastas.")
        }
        if (!canRequestPackageInstalls()) {
            openUnknownSourcesSettings()
            return ApkInstallResult.PermissionRequired
        }

        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallResult.InstallerLaunched
        } catch (e: Exception) {
            ApkInstallResult.Error("Nepavyko paleisti diegimo: ${e.localizedMessage ?: "nežinoma klaida"}")
        }
    }

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/pukispukiauskis-pixel/Cekiukas/releases/latest"

        /**
         * Compares dot-separated numeric version parts (e.g. "2.10" > "2.2", "2.1.1" > "2.1").
         */
        fun isRemoteNewer(remote: String, installed: String): Boolean {
            val rParts = parseVersionParts(remote)
            val iParts = parseVersionParts(installed)
            val maxLen = maxOf(rParts.size, iParts.size)
            for (idx in 0 until maxLen) {
                val r = rParts.getOrElse(idx) { 0 }
                val i = iParts.getOrElse(idx) { 0 }
                if (r != i) return r > i
            }
            return false
        }

        private fun parseVersionParts(version: String): List<Int> {
            return version
                .removePrefix("v")
                .removePrefix("V")
                .split('.', '-', '_')
                .mapNotNull { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() }
        }
    }
}
