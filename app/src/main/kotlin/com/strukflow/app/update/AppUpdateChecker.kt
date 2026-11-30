package com.strukflow.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class AvailableUpdate(
    val versionName: String,
    val releaseNotes: String,
    val downloadUrl: String
)

object VersionComparator {
    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latest = parseSemVer(latestTag)
        val current = parseSemVer(currentVersion)
        val maxLen = maxOf(latest.size, current.size)
        for (i in 0 until maxLen) {
            val l = latest.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseSemVer(raw: String): List<Int> =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .split(".")
            .map { it.toIntOrNull() ?: 0 }
}

@Singleton
class AppUpdateChecker @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(currentVersion: String): AvailableUpdate? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "StrukFlow-Android")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim() ?: return@use null
                if (!VersionComparator.isNewerVersion(tag, currentVersion)) return@use null

                val apkUrl = root["assets"]?.jsonArray
                    ?.mapNotNull { it.jsonObject }
                    ?.firstOrNull { asset ->
                        asset["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk", ignoreCase = true) == true
                    }
                    ?.get("browser_download_url")?.jsonPrimitive?.contentOrNull

                val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull ?: RELEASES_PAGE
                val notes = root["body"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Pembaruan fitur dan perbaikan stabilitas terbaru tersedia."

                AvailableUpdate(
                    versionName = tag.removePrefix("v").removePrefix("V"),
                    releaseNotes = notes,
                    downloadUrl = apkUrl ?: htmlUrl
                )
            }
        }.getOrNull()
    }

    companion object {
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/mhmdyusril/StrukFlow/releases/latest"
        private const val RELEASES_PAGE = "https://github.com/mhmdyusril/StrukFlow/releases/latest"
    }
}
