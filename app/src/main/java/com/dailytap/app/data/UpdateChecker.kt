package com.dailytap.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class UpdateInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val notes: String
)

sealed class UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateChecker {

    const val RELEASES_PAGE_URL = "https://github.com/rishab-maker/DailyTap/releases/latest"
    private const val LATEST_API_URL =
        "https://api.github.com/repos/rishab-maker/DailyTap/releases/latest"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun getCurrentVersionName(context: Context): String = try {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        pkgInfo.versionName ?: "1.0.0"
    } catch (_: Exception) {
        "1.0.0"
    }

    fun checkForUpdates(context: Context, callback: (UpdateCheckResult) -> Unit) {
        val currentVersion = getCurrentVersionName(context)
        executor.execute {
            val result = try {
                val conn = (URL(LATEST_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "DailyTap-Android")
                }

                val code = conn.responseCode
                if (code == 404) {
                    conn.disconnect()
                    UpdateCheckResult.UpToDate(currentVersion)
                } else if (code !in 200..299) {
                    conn.disconnect()
                    UpdateCheckResult.Error("Server returned $code")
                } else {
                    val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                    conn.disconnect()

                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", "").trim()
                    val latestVersion = tag.removePrefix("v").removePrefix("V").ifEmpty { currentVersion }
                    val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL)
                    val bodyNotes = json.optString("body", "").trim()

                    var apkUrl = htmlUrl
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url", htmlUrl)
                                break
                            }
                        }
                    }

                    if (isNewerVersion(latestVersion, currentVersion)) {
                        UpdateCheckResult.Available(
                            UpdateInfo(
                                latestVersion = latestVersion,
                                downloadUrl = apkUrl,
                                notes = bodyNotes.ifEmpty { "A newer version of DailyTap is ready to install." }
                            )
                        )
                    } else {
                        UpdateCheckResult.UpToDate(currentVersion)
                    }
                }
            } catch (_: Exception) {
                UpdateCheckResult.Error("No internet connection")
            }

            mainHandler.post { callback(result) }
        }
    }

    internal fun isNewerVersion(candidate: String, current: String): Boolean {
        val cParts = candidate.split(".").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val curParts = current.split(".").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val maxLen = maxOf(cParts.size, curParts.size)
        for (i in 0 until maxLen) {
            val a = cParts.getOrElse(i) { 0 }
            val b = curParts.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}
