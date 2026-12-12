package com.example.shelfie.update

import com.example.shelfie.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val notes: String,
    /** Direct link to the APK if the release has one, otherwise the release page. */
    val downloadUrl: String,
)

/**
 * Asks GitHub for the latest published release of this app and reports it
 * if it's newer than the installed version. Fails silently (offline, rate
 * limited, no releases yet) so it never gets in the way of opening the app.
 */
object UpdateChecker {

    suspend fun check(
        repo: String = BuildConfig.GITHUB_REPO,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateInfo? = withContext(Dispatchers.IO) {
        if (!repo.matches(Regex("""[\w.-]+/[\w.-]+"""))) return@withContext null
        try {
            val conn = URL("https://api.github.com/repos/$repo/releases/latest")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Shelfie-update-check")
            val json = try {
                if (conn.responseCode != 200) return@withContext null
                JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            } finally {
                conn.disconnect()
            }

            val latest = json.optString("tag_name").removePrefix("v").removePrefix("V")
            if (latest.isBlank() || !isNewer(latest, currentVersion)) return@withContext null

            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apkUrl = a.optString("browser_download_url")
                        break
                    }
                }
            }
            UpdateInfo(
                version = latest,
                notes = json.optString("body").trim().take(1_000),
                downloadUrl = apkUrl ?: json.optString("html_url"),
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Compares versions like 1.10.2 vs 1.9 number by number. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.parts()
        val b = current.parts()
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun String.parts(): List<Int> =
        substringBefore('-').split('.').map { p -> p.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
}
