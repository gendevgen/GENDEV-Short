package com.example.engine

import android.net.Uri
import android.webkit.CookieManager
import com.example.data.DataSaverMode
import com.example.data.GOOGLE_LOGIN_BASE_URL
import java.net.URLEncoder

object ShortsUrlPolicy {

    private val authHosts = setOf(
        "accounts.google.com",
        "accounts.google.co.id",
        "accounts.youtube.com",
        "myaccount.google.com",
        "consent.youtube.com",
        "consent.google.com",
        "gds.google.com",
        "ogs.google.com",
    )

    private val youtubeHosts = setOf(
        "m.youtube.com",
        "www.youtube.com",
        "youtube.com",
        "youtu.be",
    )

    private val blockedTrackerDomains = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "static.doubleclick.net",
        "stats.g.doubleclick.net",
    )

    private val blockedTrackerPaths = listOf(
        "/api/stats/atr",
        "/api/stats/qoe",
        "/api/stats/watchtime",
        "/api/stats/ads",
        "/pagead/",
        "/ptracking",
        "/youtubei/v1/log_event",
        "/generate_204",
        "/log_interaction",
        "/pcs/activeview",
    )

    private val heavyImageHosts = listOf(
        "yt3.ggpht.com",
        "yt3.googleusercontent.com",
        "lh3.googleusercontent.com",
    )

    fun extractShortId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in youtubeHosts) return null

        val path = uri.path ?: return null
        if (host == "youtu.be") {
            return path.trim('/').takeIf { it.length in 6..20 && it.all { c -> c.isLetterOrDigit() || c == '-' || c == '_' } }
        }
        val regex = Regex("""^/shorts/([A-Za-z0-9_-]{6,20})""")
        return regex.find(path)?.groupValues?.getOrNull(1)
    }

    fun normalizeShortUrl(rawUrl: String): String {
        val id = extractShortId(rawUrl)
        return if (id != null) "https://m.youtube.com/shorts/$id" else "https://m.youtube.com/shorts"
    }

    fun isAuthUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        return authHosts.any { host == it || host.endsWith(".$it") }
    }

    fun isShortsOrRootUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (host !in youtubeHosts) return false
        val path = uri.path.orEmpty()
        return path.startsWith("/shorts") || path.startsWith("/signin") || path.startsWith("/account")
    }

    fun isNonShortYouTubeContent(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (host !in youtubeHosts) return false
        val path = uri.path.orEmpty()
        return path == "/" ||
            path.startsWith("/watch") ||
            path.startsWith("/feed") ||
            path.startsWith("/results") ||
            path.startsWith("/channel") ||
            path.startsWith("/@") ||
            path.startsWith("/playlist")
    }

    fun buildGoogleLoginUrl(emailHint: String?): String {
        if (emailHint.isNullOrBlank()) return GOOGLE_LOGIN_BASE_URL
        val encoded = URLEncoder.encode(emailHint.trim(), Charsets.UTF_8.name())
        return "$GOOGLE_LOGIN_BASE_URL&Email=$encoded"
    }

    /**
     * Returns estimated KB saved if the request should be blocked, or 0L if allowed.
     */
    fun shouldBlockRequest(
        url: String,
        mode: DataSaverMode,
        blockTrackers: Boolean,
        isAuthFlow: Boolean,
    ): Long {
        if (isAuthFlow || mode == DataSaverMode.NORMAL) return 0L
        val lower = url.lowercase()

        // Never block core authentication or video media streams
        if (
            lower.contains("accounts.google.") ||
            lower.contains("accounts.youtube.") ||
            lower.contains("googlevideo.com/videoplayback") ||
            lower.contains("consent.") ||
            lower.contains("myaccount.google.")
        ) {
            return 0L
        }

        if (blockTrackers) {
            if (blockedTrackerDomains.any { lower.contains(it) }) return 14L
            if (blockedTrackerPaths.any { lower.contains(it) }) return 8L
        }

        if (mode == DataSaverMode.EXTREME) {
            // In Extreme Data Saver mode, skip decorative avatars and heavy preview banners
            if (heavyImageHosts.any { lower.contains(it) }) return 24L
            if (lower.contains("i.ytimg.com/vi/") && (lower.contains("maxresdefault") || lower.contains("sddefault"))) {
                return 68L
            }
            if (lower.contains("/youtubei/v1/browse") || lower.contains("/youtubei/v1/next")) {
                return 32L
            }
        }

        return 0L
    }

    fun hasActiveYouTubeSession(): Boolean {
        return runCatching {
            val cookies = CookieManager.getInstance().getCookie("https://m.youtube.com").orEmpty()
            cookies.contains("LOGIN_INFO=") ||
                (cookies.contains("SAPISID=") && cookies.contains("SSID=")) ||
                (cookies.contains("__Secure-3PAPISID=") && cookies.contains("__Secure-1PSID="))
        }.getOrDefault(false)
    }

    fun cleanUserAgent(defaultUserAgent: String): String {
        // Strip "; wv" marker so YouTube serves the lightweight modern mobile player cleanly
        // and Google sign-in flows render correctly.
        return defaultUserAgent
            .replace("; wv", "")
            .replace(Regex("""Version/\d+\.\d+\s"""), "")
            .trim()
    }
}
