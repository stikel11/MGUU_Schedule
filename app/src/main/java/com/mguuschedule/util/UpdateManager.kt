package com.mguuschedule.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@androidx.compose.runtime.Immutable
data class GitHubReleaseInfo(
    val tagName: String,
    val versionClean: String,
    val releaseTitle: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val htmlUrl: String
)

object UpdateManager {
    private const val GITHUB_API_URL = "https://api.github.com/repos/stikel11/MGUU_Schedule/releases/latest"

    suspend fun checkUpdate(): Result<GitHubReleaseInfo?> = withContext(Dispatchers.IO) {
        try {
            val response = NetworkClient.getString(
                url = GITHUB_API_URL,
                headers = mapOf("Accept" to "application/vnd.github+json"),
                timeoutMs = 10_000
            )

            val json = JsonParser.parseString(response).asJsonObject
            val tagName = json.get("tag_name")?.asString ?: ""
            val releaseTitle = json.get("name")?.asString ?: tagName
            val body = json.get("body")?.asString ?: ""
            val htmlUrl = json.get("html_url")?.asString ?: ""
            val assets = json.getAsJsonArray("assets")

            val versionClean = tagName.replace(Regex("[^0-9.]"), "")

            var downloadUrl = ""
            if (assets != null) {
                for (asset in assets) {
                    val assetObj = asset.asJsonObject
                    val name = assetObj.get("name")?.asString ?: ""
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        downloadUrl = assetObj.get("browser_download_url")?.asString ?: ""
                        break
                    }
                }
            }

            if (downloadUrl.isBlank()) {
                downloadUrl = htmlUrl
            }

            if (versionClean.isNotBlank() && downloadUrl.isNotBlank()) {
                Result.success(GitHubReleaseInfo(tagName, versionClean, releaseTitle, body, downloadUrl, htmlUrl))
            } else {
                Result.success(null) // No valid release found
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadAndInstall(context: Context, url: String, onProgress: (Int) -> Unit): Result<File> = withContext(Dispatchers.IO) {
        try {
            val file = File(context.cacheDir, "update.apk")
            NetworkClient.downloadToFile(url, file) { progress ->
                withContext(Dispatchers.Main) { onProgress(progress) }
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun installApk(context: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            AppLogger.e("UPDATE", "Ошибка установки APK: ${e.message}", e)
        }
    }

    fun isNewerVersion(current: String, fetched: String): Boolean {
        val currentParts = current.replace(Regex("[^0-9.]"), "").split(".").mapNotNull { it.toIntOrNull() }
        val fetchedParts = fetched.replace(Regex("[^0-9.]"), "").split(".").mapNotNull { it.toIntOrNull() }

        val length = maxOf(currentParts.size, fetchedParts.size)
        for (i in 0 until length) {
            val c = currentParts.getOrElse(i) { 0 }
            val f = fetchedParts.getOrElse(i) { 0 }
            if (f > c) return true
            if (f < c) return false
        }
        return false
    }
}
