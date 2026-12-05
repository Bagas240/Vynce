package com.example.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.coroutineContext

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseUrl: String,
    val publishedAt: String,
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val apkSizeBytes: Long = 0L
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Unavailable(val reason: String) : UpdateCheckResult
}

sealed interface ApkDownloadResult {
    data class Success(val apkFile: File) : ApkDownloadResult
    data class Failure(val reason: String) : ApkDownloadResult
}

@Serializable
private data class GitHubReleaseAssetPayload(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = ""
)

@Serializable
private data class GitHubLatestReleasePayload(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetPayload> = emptyList()
)

/**
 * Lightweight GitHub Releases update checker and verified APK downloader.
 * Strictly validates HTTPS URLs to GitHub / GitHub release asset hosts before downloading.
 */
object GitHubReleaseChecker {
    private val json = Json { ignoreUnknownKeys = true }
    private val repoSlugRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val versionNumberRegex = Regex("\\d+")
    private const val MAX_RESPONSE_CHARS = 131_072
    private const val MAX_APK_BYTES = 120L * 1024L * 1024L // 120 MB safety ceiling
    private const val MAX_REDIRECTS = 5

    const val CHECK_INTERVAL_MS: Long = 2L * 60L * 60L * 1000L // 2 hours for timely release discovery with low battery use

    suspend fun checkLatestRelease(
        repoSlug: String,
        currentVersion: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        if (!repoSlugRegex.matches(cleanRepo)) {
            return@withContext UpdateCheckResult.Unavailable("Format repositori GitHub tidak valid.")
        }

        val apiUrl = "https://api.github.com/repos/$cleanRepo/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                useCaches = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Vynce-Android/$currentVersion")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion)
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Unavailable("Cek GitHub mengembalikan HTTP $code.")
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4096)
                val out = StringBuilder(4096)
                while (out.length < MAX_RESPONSE_CHARS) {
                    val maxToRead = minOf(buffer.size, MAX_RESPONSE_CHARS - out.length)
                    val read = reader.read(buffer, 0, maxToRead)
                    if (read <= 0) break
                    out.append(buffer, 0, read)
                }
                out.toString()
            }
            if (body.isBlank()) {
                return@withContext UpdateCheckResult.Unavailable("Respons kosong dari GitHub.")
            }

            parseReleaseCheckResponse(
                body = body,
                repoSlug = cleanRepo,
                currentVersion = currentVersion
            )
        } catch (_: Exception) {
            UpdateCheckResult.Unavailable("Offline atau gagal menghubungi GitHub.")
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseReleaseCheckResponse(
        body: String,
        repoSlug: String,
        currentVersion: String
    ): UpdateCheckResult {
        val payload = json.decodeFromString<GitHubLatestReleasePayload>(body)
        if (payload.draft || payload.prerelease || payload.tagName.isBlank()) {
            return UpdateCheckResult.UpToDate(currentVersion)
        }

        val safeUrl = sanitizeGitHubReleaseUrl(payload.htmlUrl, repoSlug)
            ?: "https://github.com/$repoSlug/releases/latest"

        val apkAsset = selectPreferredApkAsset(payload.assets, repoSlug)
        val safeApkUrl = apkAsset?.let { sanitizeGitHubAssetUrl(it.browserDownloadUrl) }

        return if (isNewerVersion(payload.tagName, currentVersion)) {
            UpdateCheckResult.UpdateAvailable(
                GitHubReleaseInfo(
                    tagName = payload.tagName,
                    releaseName = payload.name.ifBlank { "Vynce ${payload.tagName}" },
                    releaseUrl = safeUrl,
                    publishedAt = payload.publishedAt,
                    apkDownloadUrl = safeApkUrl,
                    apkFileName = if (safeApkUrl != null) apkAsset.name else null,
                    apkSizeBytes = if (safeApkUrl != null) apkAsset.size.coerceAtLeast(0L) else 0L
                )
            )
        } else {
            UpdateCheckResult.UpToDate(currentVersion)
        }
    }

    private fun selectPreferredApkAsset(
        assets: List<GitHubReleaseAssetPayload>,
        repoSlug: String
    ): GitHubReleaseAssetPayload? {
        val validApks = assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                sanitizeGitHubReleaseUrl(asset.browserDownloadUrl, repoSlug) != null
        }
        return validApks.firstOrNull { it.name.contains("release", ignoreCase = true) }
            ?: validApks.firstOrNull()
    }

    suspend fun downloadApkWithProgress(
        downloadUrl: String,
        targetDir: File,
        fileName: String,
        expectedSizeBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val verifiedInitialUrl = sanitizeGitHubAssetUrl(downloadUrl)
            ?: return@withContext ApkDownloadResult.Failure("URL APK tidak valid atau tidak terverifikasi.")

        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return@withContext ApkDownloadResult.Failure("Gagal menyiapkan folder cache update.")
        }

        // Remove stale APK files so cache stays lightweight
        targetDir.listFiles()?.forEach { old ->
            if (old.isFile && (old.name.endsWith(".apk") || old.name.endsWith(".part"))) {
                old.delete()
            }
        }

        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        val tempFile = File(targetDir, "$safeName.part")
        val finalFile = File(targetDir, safeName)

        var currentUrl = verifiedInitialUrl
        var connection: HttpURLConnection? = null

        try {
            var redirectCount = 0
            while (true) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 20_000
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "Vynce-Android-Updater")
                }
                connection = conn
                val code = conn.responseCode
                if (code in 300..399) {
                    val nextLocation = conn.getHeaderField("Location")
                    conn.disconnect()
                    connection = null
                    if (nextLocation.isNullOrBlank() || redirectCount >= MAX_REDIRECTS) {
                        return@withContext ApkDownloadResult.Failure("Redirect unduhan gagal atau terlalu banyak.")
                    }
                    val resolved = URI(currentUrl).resolve(nextLocation).toString()
                    val verifiedRedirect = sanitizeGitHubAssetUrl(resolved)
                        ?: return@withContext ApkDownloadResult.Failure("Host redirect unduhan tidak diizinkan.")
                    currentUrl = verifiedRedirect
                    redirectCount++
                    continue
                }
                if (code !in 200..299) {
                    return@withContext ApkDownloadResult.Failure("Gagal mengunduh APK (HTTP $code).")
                }
                break
            }

            val conn = connection ?: return@withContext ApkDownloadResult.Failure("Koneksi unduhan tidak tersedia.")
            val headerLength = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSizeBytes.coerceAtLeast(0L)
            if (headerLength > MAX_APK_BYTES) {
                return@withContext ApkDownloadResult.Failure("Ukuran file APK melebihi batas aman.")
            }

            var downloaded = 0L
            var lastReported = 0L
            onProgress(0L, headerLength)

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            return@withContext ApkDownloadResult.Failure("Ukuran file unduhan melebihi batas aman.")
                        }
                        output.write(buffer, 0, read)
                        if (downloaded - lastReported >= 65_536L || (headerLength > 0L && downloaded >= headerLength)) {
                            lastReported = downloaded
                            onProgress(downloaded, headerLength)
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                tempFile.delete()
                return@withContext ApkDownloadResult.Failure("File APK yang diunduh kosong.")
            }

            onProgress(downloaded, if (headerLength > 0L) headerLength else downloaded)
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            ApkDownloadResult.Success(finalFile)
        } catch (e: Exception) {
            tempFile.delete()
            ApkDownloadResult.Failure(e.message?.takeIf { it.isNotBlank() } ?: "Gagal mengunduh pembaruan.")
        } finally {
            connection?.disconnect()
        }
    }

    internal fun isNewerVersion(candidateTag: String, currentVersion: String): Boolean {
        val candidateParts = parseVersionParts(candidateTag)
        val currentParts = parseVersionParts(currentVersion)
        if (candidateParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(candidateParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val c = candidateParts.getOrElse(i) { 0 }
            val cur = currentParts.getOrElse(i) { 0 }
            if (c > cur) return true
            if (c < cur) return false
        }
        return false
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        return versionNumberRegex.findAll(cleaned)
            .mapNotNull { it.value.toIntOrNull() }
            .toList()
    }

    internal fun sanitizeGitHubReleaseUrl(rawUrl: String, expectedRepo: String? = null): String? {
        return try {
            val uri = URI(rawUrl.trim())
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (!uri.host.equals("github.com", ignoreCase = true)) return null
            val path = uri.path ?: return null
            if (expectedRepo != null) {
                if (!path.startsWith("/$expectedRepo/")) return null
            } else {
                if (!path.contains("/releases")) return null
            }
            uri.toString()
        } catch (_: Exception) {
            null
        }
    }

    internal fun sanitizeGitHubAssetUrl(rawUrl: String): String? {
        return try {
            val uri = URI(rawUrl.trim())
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            val host = uri.host?.lowercase() ?: return null
            val allowed = host == "github.com" ||
                host == "release-assets.githubusercontent.com" ||
                host == "objects.githubusercontent.com" ||
                host.endsWith(".githubusercontent.com")
            if (!allowed) return null
            uri.toString()
        } catch (_: Exception) {
            null
        }
    }
}
