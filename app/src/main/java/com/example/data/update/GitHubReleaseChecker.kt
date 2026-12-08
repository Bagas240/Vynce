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
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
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
    val name: String? = null,
    @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String? = null
)

@Serializable
private data class GitHubLatestReleasePayload(
    @SerialName("tag_name") val tagName: String? = null,
    val name: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetPayload> = emptyList()
)

/**
 * Lightweight GitHub Releases update checker and verified APK downloader.
 * Strictly validates HTTPS URLs to GitHub / GitHub release asset hosts before downloading.
 */
object GitHubReleaseChecker {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }
    private val repoSlugRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val versionNumberRegex = Regex("\\d+")
    private val hrefApkRegex = Regex("href\\s*=\\s*\"([^\"]+\\.apk(?:\\?[^\"]*)?)\"", RegexOption.IGNORE_CASE)
    private const val MAX_RESPONSE_CHARS = 1_048_576
    private const val MAX_APK_BYTES = 120L * 1024L * 1024L // 120 MB safety ceiling
    private const val MAX_REDIRECTS = 5
    private const val MAX_ETAG_CACHE_ENTRIES = 12

    private data class CachedHttpEntry(
        val etag: String,
        val body: String
    )

    private val etagResponseCache = ConcurrentHashMap<String, CachedHttpEntry>()

    fun clearHttpCache() {
        etagResponseCache.clear()
    }

    const val CHECK_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L // 6 hours between background foreground checks

    fun cleanRepoSlug(raw: String): String {
        val trimmed = raw.trim()
            .substringBefore('?')
            .substringBefore('#')
        val withoutHost = when {
            trimmed.startsWith("https://github.com/", ignoreCase = true) ->
                trimmed.substring("https://github.com/".length)
            trimmed.startsWith("http://github.com/", ignoreCase = true) ->
                trimmed.substring("http://github.com/".length)
            trimmed.startsWith("github.com/", ignoreCase = true) ->
                trimmed.substring("github.com/".length)
            else -> trimmed
        }.trim('/')
        val withoutGit = if (withoutHost.endsWith(".git", ignoreCase = true)) {
            withoutHost.dropLast(4)
        } else {
            withoutHost
        }
        return withoutGit.trim('/')
    }

    suspend fun checkLatestRelease(
        repoSlug: String,
        currentVersion: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanRepo = cleanRepoSlug(repoSlug)
        if (!repoSlugRegex.matches(cleanRepo)) {
            return@withContext UpdateCheckResult.Unavailable("Format repositori GitHub tidak valid.")
        }

        val latestApiUrl = "https://api.github.com/repos/$cleanRepo/releases/latest"
        val latestResponse = executeGetText(latestApiUrl, currentVersion)

        when (latestResponse) {
            is HttpTextResponse.Success -> {
                return@withContext runCatching {
                    parseReleaseCheckResponse(
                        body = latestResponse.body,
                        repoSlug = cleanRepo,
                        currentVersion = currentVersion
                    )
                }.getOrElse {
                    checkLatestViaGitHubWebRedirect(cleanRepo, currentVersion)
                        ?: UpdateCheckResult.Unavailable("Gagal membaca data rilis GitHub.")
                }
            }
            is HttpTextResponse.HttpError -> {
                if (latestResponse.code == HttpURLConnection.HTTP_NOT_FOUND) {
                    // /releases/latest returns 404 both when repo has only prereleases AND when no releases exist.
                    val listApiUrl = "https://api.github.com/repos/$cleanRepo/releases?per_page=3"
                    when (val listResponse = executeGetText(listApiUrl, currentVersion)) {
                        is HttpTextResponse.Success -> {
                            return@withContext runCatching {
                                parseReleaseListResponse(
                                    body = listResponse.body,
                                    repoSlug = cleanRepo,
                                    currentVersion = currentVersion
                                )
                            }.getOrElse {
                                UpdateCheckResult.Unavailable("Gagal membaca daftar rilis GitHub.")
                            }
                        }
                        is HttpTextResponse.HttpError -> {
                            if (listResponse.code == HttpURLConnection.HTTP_NOT_FOUND) {
                                return@withContext UpdateCheckResult.Unavailable(
                                    "Repositori $cleanRepo tidak ditemukan atau bersifat privat."
                                )
                            }
                            checkLatestViaGitHubWebRedirect(cleanRepo, currentVersion)?.let { return@withContext it }
                            return@withContext UpdateCheckResult.Unavailable(
                                "Cek GitHub mengembalikan HTTP ${listResponse.code}."
                            )
                        }
                        is HttpTextResponse.NetworkFailure -> {
                            checkLatestViaGitHubWebRedirect(cleanRepo, currentVersion)?.let { return@withContext it }
                            return@withContext UpdateCheckResult.Unavailable("Offline atau gagal menghubungi GitHub.")
                        }
                    }
                } else {
                    // e.g. 403 rate limit / 429 / 5xx -> fall back to github.com web redirect which has no 60/hr API cap
                    checkLatestViaGitHubWebRedirect(cleanRepo, currentVersion)?.let { return@withContext it }
                    val reason = if (latestResponse.code == HttpURLConnection.HTTP_FORBIDDEN || latestResponse.code == 429) {
                        "Batas permintaan API GitHub tercapai. Coba lagi sebentar lagi."
                    } else {
                        "Cek GitHub mengembalikan HTTP ${latestResponse.code}."
                    }
                    return@withContext UpdateCheckResult.Unavailable(reason)
                }
            }
            is HttpTextResponse.NetworkFailure -> {
                checkLatestViaGitHubWebRedirect(cleanRepo, currentVersion)?.let { return@withContext it }
                return@withContext UpdateCheckResult.Unavailable("Offline atau gagal menghubungi GitHub.")
            }
        }
    }

    private sealed interface HttpTextResponse {
        data class Success(val body: String) : HttpTextResponse
        data class HttpError(val code: Int) : HttpTextResponse
        data object NetworkFailure : HttpTextResponse
    }

    private fun executeGetText(
        urlString: String,
        currentVersion: String,
        acceptHeader: String = "application/vnd.github+json"
    ): HttpTextResponse {
        var connection: HttpURLConnection? = null
        val cached = etagResponseCache[urlString]
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                useCaches = false
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "Vynce-Android/$currentVersion")
                if (cached != null) {
                    setRequestProperty("If-None-Match", cached.etag)
                }
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED && cached != null) {
                return HttpTextResponse.Success(cached.body)
            }
            if (code !in 200..299) {
                return HttpTextResponse.HttpError(code)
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
                HttpTextResponse.NetworkFailure
            } else {
                val responseEtag = connection.getHeaderField("ETag")?.trim()
                if (!responseEtag.isNullOrBlank()) {
                    if (etagResponseCache.size >= MAX_ETAG_CACHE_ENTRIES && !etagResponseCache.containsKey(urlString)) {
                        etagResponseCache.keys.firstOrNull()?.let { etagResponseCache.remove(it) }
                    }
                    etagResponseCache[urlString] = CachedHttpEntry(responseEtag, body)
                }
                HttpTextResponse.Success(body)
            }
        } catch (_: Exception) {
            HttpTextResponse.NetworkFailure
        } finally {
            connection?.disconnect()
        }
    }

    private fun checkLatestViaGitHubWebRedirect(
        cleanRepo: String,
        currentVersion: String
    ): UpdateCheckResult? {
        var connection: HttpURLConnection? = null
        return try {
            val latestWebUrl = "https://github.com/$cleanRepo/releases/latest"
            connection = (URL(latestWebUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "Vynce-Android/$currentVersion")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return UpdateCheckResult.Unavailable("Repositori $cleanRepo tidak ditemukan atau bersifat privat.")
            }
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")?.trim().orEmpty()
                val tag = extractTagFromReleaseRedirect(location)
                if (tag == null) {
                    // Redirected to /releases (no published release yet)
                    return UpdateCheckResult.UpToDate(currentVersion)
                }
                if (!isNewerVersion(tag, currentVersion)) {
                    return UpdateCheckResult.UpToDate(currentVersion)
                }
                val releaseUrl = sanitizeGitHubReleaseUrl(
                    URI(latestWebUrl).resolve(location).toString(),
                    cleanRepo
                ) ?: "https://github.com/$cleanRepo/releases/tag/$tag"

                val apkInfo = fetchApkAssetFromExpandedAssets(cleanRepo, tag, currentVersion)
                return UpdateCheckResult.UpdateAvailable(
                    GitHubReleaseInfo(
                        tagName = tag,
                        releaseName = "Vynce $tag",
                        releaseUrl = releaseUrl,
                        publishedAt = "",
                        apkDownloadUrl = apkInfo?.first,
                        apkFileName = apkInfo?.second,
                        apkSizeBytes = 0L
                    )
                )
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    internal fun extractTagFromReleaseRedirect(location: String): String? {
        if (location.isBlank()) return null
        val marker = "/releases/tag/"
        val idx = location.indexOf(marker, ignoreCase = true)
        if (idx < 0) return null
        val rawTag = location.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .trim('/')
        return rawTag.takeIf { it.isNotBlank() }
    }

    private fun fetchApkAssetFromExpandedAssets(
        cleanRepo: String,
        tag: String,
        currentVersion: String
    ): Pair<String, String>? {
        val encodedTag = runCatching { URLEncoder.encode(tag, "UTF-8").replace("+", "%20") }.getOrElse { tag }
        val expandedUrl = "https://github.com/$cleanRepo/releases/expanded_assets/$encodedTag"
        val response = executeGetText(expandedUrl, currentVersion, acceptHeader = "text/html")
        val html = (response as? HttpTextResponse.Success)?.body ?: return null
        return extractPreferredApkFromExpandedAssetsHtml(html, cleanRepo)
    }

    internal fun extractPreferredApkFromExpandedAssetsHtml(
        html: String,
        repoSlug: String
    ): Pair<String, String>? {
        val candidates = hrefApkRegex.findAll(html).mapNotNull { match ->
            val rawHref = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (rawHref.isEmpty()) return@mapNotNull null
            val fullUrl = when {
                rawHref.startsWith("https://", ignoreCase = true) -> rawHref
                rawHref.startsWith("/") -> "https://github.com$rawHref"
                else -> return@mapNotNull null
            }
            val verified = sanitizeGitHubAssetUrl(fullUrl) ?: return@mapNotNull null
            if (!verified.contains("/releases/download/", ignoreCase = true)) return@mapNotNull null
            if (sanitizeGitHubReleaseUrl(verified, repoSlug) == null) return@mapNotNull null
            val fileName = verified.substringAfterLast('/').substringBefore('?')
            verified to fileName
        }.toList()

        return candidates.firstOrNull { it.second.contains("release", ignoreCase = true) }
            ?: candidates.firstOrNull()
    }

    internal fun parseReleaseCheckResponse(
        body: String,
        repoSlug: String,
        currentVersion: String
    ): UpdateCheckResult {
        val payload = json.decodeFromString<GitHubLatestReleasePayload>(body)
        return evaluateReleasePayload(payload, repoSlug, currentVersion, allowPrerelease = false)
    }

    internal fun parseReleaseListResponse(
        body: String,
        repoSlug: String,
        currentVersion: String
    ): UpdateCheckResult {
        val list = json.decodeFromString<List<GitHubLatestReleasePayload>>(body)
        val nonDraft = list.filter { !it.draft && !it.tagName.isNullOrBlank() }
        val preferred = nonDraft.firstOrNull { !it.prerelease } ?: nonDraft.firstOrNull()
            ?: return UpdateCheckResult.UpToDate(currentVersion)
        return evaluateReleasePayload(preferred, repoSlug, currentVersion, allowPrerelease = true)
    }

    private fun evaluateReleasePayload(
        payload: GitHubLatestReleasePayload,
        repoSlug: String,
        currentVersion: String,
        allowPrerelease: Boolean
    ): UpdateCheckResult {
        val tag = payload.tagName?.trim().orEmpty()
        if (payload.draft || (!allowPrerelease && payload.prerelease) || tag.isEmpty()) {
            return UpdateCheckResult.UpToDate(currentVersion)
        }

        val safeUrl = payload.htmlUrl?.let { sanitizeGitHubReleaseUrl(it, repoSlug) }
            ?: "https://github.com/$repoSlug/releases/latest"

        val apkAsset = selectPreferredApkAsset(payload.assets, repoSlug)
        val rawApkUrl = apkAsset?.browserDownloadUrl?.trim().orEmpty()
        val safeApkUrl = if (rawApkUrl.isNotEmpty()) sanitizeGitHubAssetUrl(rawApkUrl) else null
        val apkName = apkAsset?.name?.trim()?.takeIf { it.isNotEmpty() }

        return if (isNewerVersion(tag, currentVersion)) {
            UpdateCheckResult.UpdateAvailable(
                GitHubReleaseInfo(
                    tagName = tag,
                    releaseName = payload.name?.trim().orEmpty().ifBlank { "Vynce $tag" },
                    releaseUrl = safeUrl,
                    publishedAt = payload.publishedAt?.trim().orEmpty(),
                    apkDownloadUrl = safeApkUrl,
                    apkFileName = if (safeApkUrl != null) apkName else null,
                    apkSizeBytes = if (safeApkUrl != null) (apkAsset?.size?.coerceAtLeast(0L) ?: 0L) else 0L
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
            val assetName = asset.name?.trim().orEmpty()
            val url = asset.browserDownloadUrl?.trim().orEmpty()
            assetName.endsWith(".apk", ignoreCase = true) &&
                (sanitizeGitHubReleaseUrl(url, repoSlug) != null || sanitizeGitHubAssetUrl(url) != null)
        }
        return validApks.firstOrNull { (it.name ?: "").contains("release", ignoreCase = true) }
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

        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        val tempFile = File(targetDir, "$safeName.part")
        val finalFile = File(targetDir, safeName)

        val reuseCachedApk = finalFile.isFile &&
            expectedSizeBytes > 0L &&
            finalFile.length() == expectedSizeBytes

        // Remove stale APK/part files while preserving a verified cached match for this release
        targetDir.listFiles()?.forEach { old ->
            if (old.isFile && (old.name.endsWith(".apk") || old.name.endsWith(".part"))) {
                if (!reuseCachedApk || old.absolutePath != finalFile.absolutePath) {
                    old.delete()
                }
            }
        }

        if (reuseCachedApk) {
            onProgress(expectedSizeBytes, expectedSizeBytes)
            return@withContext ApkDownloadResult.Success(finalFile)
        }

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
                    useCaches = false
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
                val cleanExpected = cleanRepoSlug(expectedRepo).lowercase(Locale.US)
                if (!path.lowercase(Locale.US).startsWith("/$cleanExpected/")) return null
            } else {
                if (!path.contains("/releases", ignoreCase = true)) return null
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
            val host = uri.host?.lowercase(Locale.US) ?: return null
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
