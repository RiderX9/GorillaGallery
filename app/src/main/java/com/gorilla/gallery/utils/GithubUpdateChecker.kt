package com.gorilla.gallery.utils

import android.os.Build
import com.gorilla.gallery.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GithubReleaseUpdate(
    val version: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val sizeBytes: Long,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GithubReleaseUpdate) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object Failed : UpdateCheckResult
}

/**
 * Fetches the latest GitHub release for GorillaGallery, selects the APK matching the device's
 * supported ABIs (with universal/first-APK/release-page fallback), and checks if it's newer.
 */
suspend fun checkLatestGithubUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
    try {
        val url = URL("https://api.github.com/repos/RiderX9/GorillaGallery/releases/latest")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/vnd.github.v3+json")
        }
        try {
            if (connection.responseCode != 200) return@withContext UpdateCheckResult.Failed
            val json = connection.inputStream.bufferedReader().use { it.readText() }
            val obj = JSONObject(json)
            val tag = obj.getString("tag_name").removePrefix("v").removePrefix("V")
            val htmlUrl = obj.getString("html_url")
            val current = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V")

            if (!VersionUtils.isNewerVersion(current, tag)) {
                return@withContext UpdateCheckResult.UpToDate
            }

            var bestAsset: JSONObject? = null
            var fallbackAsset: JSONObject? = null
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                val apkAssets = mutableListOf<JSONObject>()
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.getString("name").lowercase().endsWith(".apk")) {
                        apkAssets.add(asset)
                    }
                }
                if (apkAssets.isNotEmpty()) {
                    fallbackAsset = apkAssets.first()
                    for (asset in apkAssets) {
                        if (asset.getString("name").lowercase().contains("universal")) {
                            fallbackAsset = asset
                            break
                        }
                    }
                    abiLoop@ for (abi in Build.SUPPORTED_ABIS) {
                        val abiLower = abi.lowercase()
                        for (asset in apkAssets) {
                            val name = asset.getString("name").lowercase()
                            if (abiLower.contains("arm64") && name.contains("arm64")) {
                                bestAsset = asset
                                break@abiLoop
                            }
                            if (abiLower.contains("v7a") && (name.contains("arm7") || name.contains("v7a") || name.contains("armeabi"))) {
                                bestAsset = asset
                                break@abiLoop
                            }
                            if (abiLower.contains("x86_64") && (name.contains("x86_64") || name.contains("x86-64"))) {
                                bestAsset = asset
                                break@abiLoop
                            }
                            if (abiLower == "x86" && name.contains("x86") && !name.contains("64")) {
                                bestAsset = asset
                                break@abiLoop
                            }
                        }
                    }
                }
            }

            val chosenAsset = bestAsset ?: fallbackAsset
            val finalUrl = chosenAsset?.optString("browser_download_url").orEmpty().ifBlank { htmlUrl }
            val assetSize = chosenAsset?.optLong("size", 0L) ?: 0L
            val rawNotes = obj.optString("body", "").trim()
            val cleanNotes = rawNotes
                .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
                .replace("**", "")
                .trim()

            UpdateCheckResult.UpdateAvailable(
                GithubReleaseUpdate(
                    version = tag,
                    downloadUrl = finalUrl,
                    releaseNotes = cleanNotes,
                    sizeBytes = assetSize,
                )
            )
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        e.printStackTrace()
        UpdateCheckResult.Failed
    }
}
