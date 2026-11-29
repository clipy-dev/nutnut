package dev.clipy.nutnut.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import dev.clipy.nutnut.BuildConfig
import dev.clipy.nutnut.logic.isRemoteNewer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateOffer(
    val versionName: String,
    val pageUrl: String,
    val apkUrl: String?,
)

sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data object Failed : UpdateResult
    data object NoRelease : UpdateResult
    data class Available(val offer: UpdateOffer) : UpdateResult
}

class UpdateChecker(private val http: OkHttpClient) {
    fun check(): UpdateResult {
        val client = http.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()
        val request = Request.Builder()
            .url("https://api.github.com/repos/clipy-dev/nutnut/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "NutNut/${BuildConfig.VERSION_NAME}")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) return UpdateResult.NoRelease
                if (!response.isSuccessful) return UpdateResult.Failed
                val body = response.body?.string() ?: return UpdateResult.Failed
                parseRelease(body, BuildConfig.VERSION_NAME)
            }
        } catch (_: Exception) {
            UpdateResult.Failed
        }
    }

    companion object {
        fun enqueueDownload(context: Context, offer: UpdateOffer): Boolean {
            val apk = offer.apkUrl
            if (apk == null) {
                return openPage(context, offer.pageUrl)
            }
            return try {
                val manager = context.getSystemService(DownloadManager::class.java) ?: return false
                val request = DownloadManager.Request(Uri.parse(apk))
                    .setTitle(context.getString(dev.clipy.nutnut.R.string.download_title, offer.versionName))
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS,
                        "nutnut-${offer.versionName}.apk",
                    )
                manager.enqueue(request)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun openPage(context: Context, url: String): Boolean {
            return try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}

fun parseRelease(body: String, currentVersion: String): UpdateResult {
    val json = JSONObject(body)
    val tag = json.optString("tag_name")
    if (tag.isBlank()) return UpdateResult.Failed
    if (!isRemoteNewer(currentVersion, tag)) return UpdateResult.UpToDate
    val page = json.optString("html_url")
    val assets = json.optJSONArray("assets")
    var apk: String? = null
    var fallback: String? = null
    if (assets != null) {
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (!name.endsWith(".apk") || url.isBlank()) continue
            if (fallback == null) fallback = url
            if (!name.contains("debug", ignoreCase = true)) {
                apk = url
                break
            }
        }
    }
    return UpdateResult.Available(
        UpdateOffer(
            versionName = tag.removePrefix("v").removePrefix("V"),
            pageUrl = page.ifBlank { "https://github.com/clipy-dev/nutnut/releases" },
            apkUrl = apk ?: fallback,
        ),
    )
}
