package com.example.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseUrl: String,
    val publishedAt: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Unavailable(val reason: String) : UpdateCheckResult
}

@Serializable
private data class GitHubLatestReleasePayload(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false
)

/**
 * Lightweight, data-saving GitHub Releases update checker.
 * Strictly validates HTTPS URLs to GitHub only, never downloads/executes code dynamically,
 * and opens verified release pages in the user's browser when confirmed.
 */
object GitHubReleaseChecker {
    private val json = Json { ignoreUnknownKeys = true }
    private val repoSlugRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val versionNumberRegex = Regex("\\d+")
    private const val MAX_RESPONSE_CHARS = 65_536

    const val CHECK_INTERVAL_MS: Long = 12L * 60L * 60L * 1000L // 12 hours to save data & battery

    suspend fun checkLatestRelease(
        repoSlug: String,
        currentVersion: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
        if (!repoSlugRegex.matches(cleanRepo)) {
            return@withContext UpdateCheckResult.Unavailable("Invalid GitHub repository format.")
        }

        val apiUrl = "https://api.github.com/repos/$cleanRepo/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                useCaches = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Vynce-Android/$currentVersion")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion)
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Unavailable("GitHub check returned HTTP $code.")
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
                return@withContext UpdateCheckResult.Unavailable("Empty response from GitHub.")
            }

            val payload = json.decodeFromString<GitHubLatestReleasePayload>(body)
            if (payload.draft || payload.prerelease || payload.tagName.isBlank()) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion)
            }

            val safeUrl = sanitizeGitHubReleaseUrl(payload.htmlUrl, cleanRepo)
                ?: "https://github.com/$cleanRepo/releases/latest"

            if (isNewerVersion(payload.tagName, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(
                    GitHubReleaseInfo(
                        tagName = payload.tagName,
                        releaseName = payload.name.ifBlank { "Vynce ${payload.tagName}" },
                        releaseUrl = safeUrl,
                        publishedAt = payload.publishedAt
                    )
                )
            } else {
                UpdateCheckResult.UpToDate(currentVersion)
            }
        } catch (_: Exception) {
            UpdateCheckResult.Unavailable("Offline or unable to reach GitHub.")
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
}
