package cz.helicode.hondaescanner.data.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import cz.helicode.hondaescanner.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

data class ReleaseAssetCandidate(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class UpdateCheckResponse(
    val updateInfo: AppUpdateInfo?,
    val cachedTag: String? = null,
    val rawJson: String? = null,
    val shouldCacheAndCooldown: Boolean = true
)

object AppUpdateManager {

    const val GITHUB_LATEST_RELEASE_URL =
        "https://api.github.com/repos/Heshtor/honda-e-scanner/releases/latest"
    const val ALLOWED_APK_URL_PREFIX =
        "https://github.com/Heshtor/honda-e-scanner/releases/download/"
    const val GITHUB_RELEASES_PAGE_URL =
        "https://github.com/Heshtor/honda-e-scanner/releases/latest"
    const val GITHUB_RELEASE_TAG_URL_PREFIX =
        "https://github.com/Heshtor/honda-e-scanner/releases/tag/"
    const val DEFAULT_APK_FILE_NAME = "HondaEScanner.apk"
    const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours

    private const val UPDATES_DIR = "updates"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MIN_VALID_APK_BYTES = 100_000L

    /**
     * Returns true if enough time has elapsed since [lastCheckMs] (or if never checked / clock moved backwards).
     */
    fun shouldRunAutoCheck(
        lastCheckMs: Long,
        nowMs: Long,
        intervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (lastCheckMs <= 0L) return true
        val elapsed = nowMs - lastCheckMs
        return elapsed < 0L || elapsed >= intervalMs
    }

    /**
     * Compares two semantic version strings (e.g. "2.2.0" vs "v2.3.0" or "2.10.0").
     * Returns true strictly when [latestVersion] is numerically greater than [currentVersion].
     */
    fun isNewerVersion(currentVersion: String, latestVersion: String): Boolean {
        val currentParts = parseVersionParts(currentVersion)
        val latestParts = parseVersionParts(latestVersion)
        if (currentParts.isEmpty() || latestParts.isEmpty()) return false

        val maxLen = maxOf(currentParts.size, latestParts.size)
        for (i in 0 until maxLen) {
            val cur = currentParts.getOrElse(i) { 0 }
            val lat = latestParts.getOrElse(i) { 0 }
            if (lat != cur) return lat > cur
        }
        return false
    }

    internal fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { segment ->
            segment.trim().toIntOrNull()
        }
    }

    fun isTrustedApkUrl(url: String): Boolean {
        return url.startsWith(ALLOWED_APK_URL_PREFIX, ignoreCase = false) &&
            url.endsWith(".apk", ignoreCase = true)
    }

    fun selectApkAsset(assets: List<ReleaseAssetCandidate>): ReleaseAssetCandidate? {
        return assets.firstOrNull {
            it.name.equals("HondaEScanner.apk", ignoreCase = true) && isTrustedApkUrl(it.downloadUrl)
        } ?: assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && isTrustedApkUrl(it.downloadUrl)
        }
    }

    /**
     * Normalizes line endings and trims excessive blank lines in GitHub release notes
     * while preserving Markdown syntax (headings, **bold**, *italic*, `code`, bullet lists)
     * for rich rendering in the update dialog.
     */
    fun formatReleaseNotes(rawNotes: String): String {
        if (rawNotes.isBlank()) return ""
        return rawNotes
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun formatBytesMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.ENGLISH, "%.1f MB", mb)
    }

    /**
     * Extracts the release tag (e.g. "v2.2.0") from GitHub's HTTP 302 Location header on
     * `https://github.com/Heshtor/honda-e-scanner/releases/latest`.
     */
    fun extractTagFromRedirectLocation(location: String?): String? {
        if (location.isNullOrBlank()) return null
        val marker = "/releases/tag/"
        val idx = location.indexOf(marker)
        if (idx < 0) return null
        val rawTag = location.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .trim('/')
            .trim()
        return rawTag.takeIf { it.isNotEmpty() }
    }

    /**
     * Checks for a newer release WITHOUT hitting `api.github.com` during normal up-to-date checks:
     * 1. Sends a lightweight `HEAD` request to `github.com/.../releases/latest` (not subject to the
     *    60 req/hr REST API limit) and reads the latest tag from the HTTP 302 `Location` header.
     * 2. Only if a newer version exists: reuses local cached JSON for that tag if available, otherwise
     *    fetches release notes once from `api.github.com`, with a direct `github.com` APK `HEAD` fallback
     *    in case the REST API is rate-limited.
     */
    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
        cachedTag: String? = null,
        cachedJson: String? = null
    ): Result<UpdateCheckResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val latestTag = fetchLatestTagViaRedirect()
                    ?: throw IOException("Could not resolve latest release tag")

                // Already up to date -> 0 calls to api.github.com!
                if (!isNewerVersion(currentVersion, latestTag)) {
                    return@runCatching UpdateCheckResponse(
                        updateInfo = null,
                        shouldCacheAndCooldown = true
                    )
                }

                // Reuse locally cached release details for this exact newer tag (0 calls to api.github.com!)
                if (cachedTag.equals(latestTag, ignoreCase = true) && !cachedJson.isNullOrBlank()) {
                    val cachedInfo = parseGitHubReleaseJson(cachedJson)
                    if (cachedInfo != null) {
                        return@runCatching UpdateCheckResponse(
                            updateInfo = cachedInfo,
                            cachedTag = latestTag,
                            rawJson = cachedJson,
                            shouldCacheAndCooldown = true
                        )
                    }
                }

                // Newer tag detected for the first time -> try 1 single API call for release notes & APK metadata
                val apiResult = runCatching { fetchReleaseJsonFromApi() }.getOrNull()
                if (apiResult != null) {
                    val parsed = parseGitHubReleaseJson(apiResult)
                    if (parsed != null) {
                        return@runCatching UpdateCheckResponse(
                            updateInfo = parsed,
                            cachedTag = latestTag,
                            rawJson = apiResult,
                            shouldCacheAndCooldown = true
                        )
                    }
                    // Newer release exists on GitHub but CI has not attached HondaEScanner.apk yet ->
                    // skip cooldown so the next launch picks it up immediately once CI finishes.
                    return@runCatching UpdateCheckResponse(
                        updateInfo = null,
                        shouldCacheAndCooldown = false
                    )
                }

                // Fallback if api.github.com is rate-limited (HTTP 403) or unreachable:
                // verify directly on github.com whether HondaEScanner.apk is attached for this tag.
                val directApkUrl = "$ALLOWED_APK_URL_PREFIX$latestTag/$DEFAULT_APK_FILE_NAME"
                val directApkSize = probeApkAssetSize(directApkUrl)
                    ?: return@runCatching UpdateCheckResponse(
                        updateInfo = null,
                        shouldCacheAndCooldown = false
                    )

                UpdateCheckResponse(
                    updateInfo = AppUpdateInfo(
                        versionName = latestTag.removePrefix("v").removePrefix("V"),
                        tagName = latestTag,
                        releaseNotes = "",
                        releaseUrl = "$GITHUB_RELEASE_TAG_URL_PREFIX$latestTag",
                        apkDownloadUrl = directApkUrl,
                        apkFileName = DEFAULT_APK_FILE_NAME,
                        apkSizeBytes = directApkSize
                    ),
                    shouldCacheAndCooldown = true
                )
            }
        }

    private fun fetchLatestTagViaRedirect(): String? {
        val connection = (URL(GITHUB_RELEASES_PAGE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "HondaEScanner-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = connection.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                extractTagFromRedirectLocation(connection.getHeaderField("Location"))
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchReleaseJsonFromApi(): String {
        val connection = (URL(GITHUB_LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "HondaEScanner-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP $code")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Checks via `HEAD` (following HTTPS redirect to release-assets.githubusercontent.com)
     * whether the APK file exists for the tag, returning its size in bytes or null if 404/unavailable.
     */
    private fun probeApkAssetSize(apkUrl: String): Long? {
        if (!isTrustedApkUrl(apkUrl)) return null
        return runCatching {
            val conn = openFollowingRedirects(apkUrl, method = "HEAD")
            try {
                conn.contentLengthLong.coerceAtLeast(0L)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    internal fun parseGitHubReleaseJson(jsonText: String): AppUpdateInfo? {
        val root = JSONObject(jsonText)
        if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
            return null
        }
        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null
        val versionName = tagName.removePrefix("v").removePrefix("V")
        val releaseUrl = root.optString("html_url", GITHUB_RELEASES_PAGE_URL)
            .takeIf { it.startsWith("https://github.com/Heshtor/honda-e-scanner/") }
            ?: GITHUB_RELEASES_PAGE_URL
        val releaseNotes = formatReleaseNotes(root.optString("body", ""))

        val assetsArray = root.optJSONArray("assets") ?: return null
        val candidates = buildList {
            for (i in 0 until assetsArray.length()) {
                val item = assetsArray.optJSONObject(i) ?: continue
                add(
                    ReleaseAssetCandidate(
                        name = item.optString("name", ""),
                        downloadUrl = item.optString("browser_download_url", ""),
                        sizeBytes = item.optLong("size", 0L)
                    )
                )
            }
        }

        // Only advertise update once CI has finished attaching the signed APK asset
        val apkAsset = selectApkAsset(candidates) ?: return null
        return AppUpdateInfo(
            versionName = versionName,
            tagName = tagName,
            releaseNotes = releaseNotes,
            releaseUrl = releaseUrl,
            apkDownloadUrl = apkAsset.downloadUrl,
            apkFileName = apkAsset.name,
            apkSizeBytes = apkAsset.sizeBytes
        )
    }

    suspend fun downloadApk(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isTrustedApkUrl(update.apkDownloadUrl)) {
                throw SecurityException("Untrusted APK URL")
            }

            val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
            val safeVersion = update.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")
            val targetFile = File(updatesDir, "HondaEScanner-$safeVersion.apk")
            val tempFile = File(updatesDir, "HondaEScanner-$safeVersion.apk.part")

            // Clean up any other stale update files before downloading
            updatesDir.listFiles()?.forEach { existing ->
                if (existing != targetFile) {
                    existing.delete()
                }
            }

            // Reuse already downloaded verified APK for this exact version if present
            if (isValidApkFile(targetFile, update.apkSizeBytes)) {
                onProgress(targetFile.length(), targetFile.length())
                return@runCatching targetFile
            }
            if (targetFile.exists()) {
                targetFile.delete()
            }

            val connection = openFollowingRedirects(update.apkDownloadUrl)
            try {
                val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
                var downloaded = 0L
                var lastReportMs = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportMs = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (!isValidApkFile(tempFile, totalBytes)) {
                    tempFile.delete()
                    throw IOException("Downloaded APK file is incomplete or corrupted")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(targetFile.length(), targetFile.length())
                targetFile
            } catch (e: Throwable) {
                tempFile.delete()
                throw e
            } finally {
                connection.disconnect()
            }
        }
    }

    /**
     * Follows up to 5 HTTPS redirects manually (HttpURLConnection does not always redirect across
     * github.com -> objects.githubusercontent.com reliably on all Android builds).
     */
    private fun openFollowingRedirects(initialUrl: String, method: String = "GET"): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(5) {
            val url = URL(currentUrl)
            if (!url.protocol.equals("https", ignoreCase = true)) {
                throw SecurityException("Only HTTPS downloads are allowed")
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "HondaEScanner-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Empty redirect location (HTTP $code)")
                }
                currentUrl = URL(url, location).toString()
            } else if (code == HttpURLConnection.HTTP_OK) {
                return conn
            } else {
                conn.disconnect()
                throw IOException("HTTP $code")
            }
        }
        throw IOException("Too many redirects")
    }

    internal fun isValidApkFile(file: File, expectedSizeBytes: Long): Boolean {
        if (!file.exists() || !file.isFile) return false
        val len = file.length()
        if (len < MIN_VALID_APK_BYTES) return false
        if (expectedSizeBytes > 0L && len != expectedSizeBytes) return false
        // Verify ZIP/APK magic header (PK\x03\x04)
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                input.read(header) == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    fun cleanupOldApks(context: Context) {
        runCatching {
            val updatesDir = File(context.cacheDir, UPDATES_DIR)
            if (updatesDir.exists()) {
                updatesDir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
