package com.gorilla.gallery.utils

import android.os.Build
import androidx.core.text.HtmlCompat
import com.gorilla.gallery.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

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

private data class ApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

private const val REPO_PATH = "RiderX9/GorillaGallery"
private const val GITHUB_WEB_BASE = "https://github.com"
private const val RELEASES_LATEST_WEB_URL = "$GITHUB_WEB_BASE/$REPO_PATH/releases/latest"
private const val RELEASES_LATEST_API_URL = "https://api.github.com/repos/$REPO_PATH/releases/latest"
private const val RELEASES_ATOM_URL = "$GITHUB_WEB_BASE/$REPO_PATH/releases.atom"
private const val CONNECT_TIMEOUT_MS = 8_000
private const val READ_TIMEOUT_MS = 8_000

private fun userAgentHeader(): String = "GorillaGallery/${BuildConfig.VERSION_NAME}"

/**
 * Fetches the latest GitHub release for GorillaGallery, selects the APK matching the device's
 * supported ABIs (with universal/first-APK/release-page fallback), and checks if it's newer.
 *
 * Checks the non-API web redirect first so up-to-date checks never hit GitHub's 60 req/hr
 * unauthenticated `api.github.com` rate limit (common on CGNAT/mobile/shared Wi-Fi IPs), and
 * falls back to GitHub's web asset/atom pages if `api.github.com` is rate-limited when an update
 * is available.
 */
suspend fun checkLatestGithubUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
    try {
        val current = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V")

        // Step 1: Fast HEAD check on the non-API latest-release redirect (not rate-limited).
        val webRawTag = fetchLatestTagFromWebRedirect()
        if (webRawTag != null) {
            val cleanTag = webRawTag.removePrefix("v").removePrefix("V")
            if (!VersionUtils.isNewerVersion(current, cleanTag)) {
                return@withContext UpdateCheckResult.UpToDate
            }
            // A newer version exists: try the REST API first for exact byte size & markdown notes,
            // then seamlessly fall back to GitHub's web endpoints if the API is rate-limited.
            fetchUpdateFromGithubApi(current)?.let { return@withContext it }
            return@withContext fetchUpdateFromGithubWeb(webRawTag, cleanTag)
        }

        // Step 2: If web redirect couldn't determine a tag, fall back to the REST API directly.
        fetchUpdateFromGithubApi(current) ?: UpdateCheckResult.Failed
    } catch (e: Exception) {
        e.printStackTrace()
        UpdateCheckResult.Failed
    }
}

private fun fetchLatestTagFromWebRedirect(): String? = runCatching {
    val connection = (URL(RELEASES_LATEST_WEB_URL).openConnection() as HttpURLConnection).apply {
        requestMethod = "HEAD"
        instanceFollowRedirects = false
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("User-Agent", userAgentHeader())
    }
    try {
        val code = connection.responseCode
        if (code in 300..399) {
            val location = connection.getHeaderField("Location").orEmpty()
            val encodedTag = location
                .substringAfter("/releases/tag/", "")
                .substringBefore("?")
                .substringBefore("#")
                .trim()
            if (encodedTag.isNotEmpty()) {
                URLDecoder.decode(encodedTag, "UTF-8")
            } else {
                null
            }
        } else {
            null
        }
    } finally {
        connection.disconnect()
    }
}.getOrNull()

private fun fetchUpdateFromGithubApi(current: String): UpdateCheckResult? = runCatching {
    val connection = (URL(RELEASES_LATEST_API_URL).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("Accept", "application/vnd.github.v3+json")
        setRequestProperty("User-Agent", userAgentHeader())
    }
    try {
        if (connection.responseCode != 200) return@runCatching null
        val json = connection.inputStream.bufferedReader().use { it.readText() }
        val obj = JSONObject(json)
        val tag = obj.getString("tag_name").removePrefix("v").removePrefix("V")
        val htmlUrl = obj.getString("html_url")

        if (!VersionUtils.isNewerVersion(current, tag)) {
            return@runCatching UpdateCheckResult.UpToDate
        }

        val apkAssets = mutableListOf<ApkAsset>()
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                if (name.lowercase().endsWith(".apk")) {
                    apkAssets.add(
                        ApkAsset(
                            name = name,
                            downloadUrl = asset.optString("browser_download_url", ""),
                            sizeBytes = asset.optLong("size", 0L),
                        )
                    )
                }
            }
        }

        val chosenAsset = selectBestApkAsset(apkAssets)
        val finalUrl = chosenAsset?.downloadUrl.orEmpty().ifBlank { htmlUrl }
        val assetSize = chosenAsset?.sizeBytes ?: 0L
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
}.getOrNull()

private fun fetchUpdateFromGithubWeb(rawTag: String, cleanTag: String): UpdateCheckResult {
    val encodedTag = URLEncoder.encode(rawTag, "UTF-8").replace("+", "%20")
    val htmlUrl = "$GITHUB_WEB_BASE/$REPO_PATH/releases/tag/$encodedTag"
    val assetsUrl = "$GITHUB_WEB_BASE/$REPO_PATH/releases/expanded_assets/$encodedTag"

    val apkAssets = fetchApkAssetsFromWeb(assetsUrl)
    val chosenAsset = selectBestApkAsset(apkAssets)
    val finalUrl = chosenAsset?.downloadUrl.orEmpty().ifBlank { htmlUrl }
    val assetSize = chosenAsset?.sizeBytes ?: 0L
    val releaseNotes = fetchReleaseNotesFromAtom(rawTag).orEmpty()

    return UpdateCheckResult.UpdateAvailable(
        GithubReleaseUpdate(
            version = cleanTag,
            downloadUrl = finalUrl,
            releaseNotes = releaseNotes,
            sizeBytes = assetSize,
        )
    )
}

private fun fetchApkAssetsFromWeb(assetsUrl: String): List<ApkAsset> = runCatching {
    val connection = (URL(assetsUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = true
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("User-Agent", userAgentHeader())
    }
    try {
        if (connection.responseCode != 200) return@runCatching emptyList()
        val html = connection.inputStream.bufferedReader().use { it.readText() }
        val hrefRegex = Regex("""href="(/$REPO_PATH/releases/download/[^"]+\.apk)"""", RegexOption.IGNORE_CASE)
        val sizeRegex = Regex(""">(\d+(?:\.\d+)?)\s*(Bytes|B|KB|MB|GB)<""", RegexOption.IGNORE_CASE)

        val assets = mutableListOf<ApkAsset>()
        for (row in html.split("<li")) {
            val hrefMatch = hrefRegex.find(row) ?: continue
            val relativePath = hrefMatch.groupValues[1]
            val name = URLDecoder.decode(relativePath.substringAfterLast("/"), "UTF-8")
            val sizeMatch = sizeRegex.find(row)
            val sizeBytes = if (sizeMatch != null) {
                parseHumanSizeToBytes(
                    value = sizeMatch.groupValues[1].toDoubleOrNull() ?: 0.0,
                    unit = sizeMatch.groupValues[2],
                )
            } else {
                0L
            }
            assets.add(
                ApkAsset(
                    name = name,
                    downloadUrl = "$GITHUB_WEB_BASE$relativePath",
                    sizeBytes = sizeBytes,
                )
            )
        }
        assets
    } finally {
        connection.disconnect()
    }
}.getOrDefault(emptyList())

private fun parseHumanSizeToBytes(value: Double, unit: String): Long {
    val multiplier = when (unit.uppercase()) {
        "GB" -> 1024.0 * 1024.0 * 1024.0
        "MB" -> 1024.0 * 1024.0
        "KB" -> 1024.0
        else -> 1.0
    }
    return (value * multiplier).toLong().coerceAtLeast(0L)
}

private fun fetchReleaseNotesFromAtom(rawTag: String): String? = runCatching {
    val connection = (URL(RELEASES_ATOM_URL).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = true
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("User-Agent", userAgentHeader())
    }
    try {
        if (connection.responseCode != 200) return@runCatching null
        val xml = connection.inputStream.bufferedReader().use { it.readText() }
        val entryRegex = Regex("""<entry>.*?</entry>""", RegexOption.DOT_MATCHES_ALL)
        val entries = entryRegex.findAll(xml).map { it.value }.toList()
        if (entries.isEmpty()) return@runCatching null

        val targetEntry = entries.firstOrNull { entry ->
            entry.contains("/releases/tag/$rawTag\"") || entry.contains("/$rawTag</id>")
        } ?: entries.first()

        val contentMatch = Regex("""<content[^>]*>(.*?)</content>""", RegexOption.DOT_MATCHES_ALL)
            .find(targetEntry) ?: return@runCatching null
        val escapedHtml = contentMatch.groupValues[1]
        val html = escapedHtml
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .replace(Regex("""<li[^>]*>\s*<p>""", RegexOption.IGNORE_CASE), "<li>• ")
            .replace(Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE), "<li>• ")

        HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
            .replace('\u00A0', ' ')
            .replace(Regex("""[ \t]+\n"""), "\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    } finally {
        connection.disconnect()
    }
}.getOrNull()

private fun selectBestApkAsset(apkAssets: List<ApkAsset>): ApkAsset? {
    if (apkAssets.isEmpty()) return null
    var fallbackAsset = apkAssets.first()
    for (asset in apkAssets) {
        if (asset.name.lowercase().contains("universal")) {
            fallbackAsset = asset
            break
        }
    }
    for (abi in Build.SUPPORTED_ABIS) {
        val abiLower = abi.lowercase()
        for (asset in apkAssets) {
            val name = asset.name.lowercase()
            if (abiLower.contains("arm64") && name.contains("arm64")) {
                return asset
            }
            if (abiLower.contains("v7a") && (name.contains("arm7") || name.contains("v7a") || name.contains("armeabi"))) {
                return asset
            }
            if (abiLower.contains("x86_64") && (name.contains("x86_64") || name.contains("x86-64"))) {
                return asset
            }
            if (abiLower == "x86" && name.contains("x86") && !name.contains("64")) {
                return asset
            }
        }
    }
    return fallbackAsset
}
