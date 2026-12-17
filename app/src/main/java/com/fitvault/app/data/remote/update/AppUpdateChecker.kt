package com.fitvault.app.data.remote.update

import android.content.Context
import com.fitvault.app.AppConfig
import com.fitvault.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class RemoteAppVersionDto(
    val appName: String = "Crinkle",
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkFile: String = "",
    val apkUrl: String? = null,
    val downloadPageUrl: String? = null,
    val sizeMb: Double? = null,
    val releaseNotes: List<String> = emptyList()
)

data class AvailableAppUpdate(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val sizeMb: Double?,
    val releaseNotes: List<String>
)

class AppUpdateChecker(
    context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val prefs = context.applicationContext
        .getSharedPreferences("fitvault_update_prefs", Context.MODE_PRIVATE)

    suspend fun checkForUpdate(force: Boolean = false): AvailableAppUpdate? =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (!force) {
                val lastCheck = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
                if (now - lastCheck < AUTO_CHECK_INTERVAL_MS) {
                    return@withContext null
                }
            }

            prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()

            val body = runCatching {
                val sep = if ('?' in AppConfig.UPDATE_VERSION_URL) "&" else "?"
                val bustedUrl = "${AppConfig.UPDATE_VERSION_URL}${sep}t=$now"
                val request = Request.Builder()
                    .url(bustedUrl)
                    .cacheControl(CacheControl.FORCE_NETWORK)
                    .get()
                    .build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()
                }
            }.getOrNull() ?: return@withContext null

            parseUpdateIfNewer(body, BuildConfig.VERSION_CODE)
        }

    companion object {
        private const val KEY_LAST_CHECK_MS = "last_update_check_ms"
        private const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // Check at most every 6 hours automatically

        private val parser = Json { ignoreUnknownKeys = true }

        internal fun parseUpdateIfNewer(
            jsonString: String,
            currentVersionCode: Int
        ): AvailableAppUpdate? {
            val dto = runCatching {
                parser.decodeFromString<RemoteAppVersionDto>(jsonString)
            }.getOrNull() ?: return null

            if (dto.versionCode <= currentVersionCode || dto.versionName.isBlank()) {
                return null
            }

            val resolvedUrl = when {
                !dto.apkUrl.isNullOrBlank() -> dto.apkUrl.trim()
                dto.apkFile.isNotBlank() ->
                    AppConfig.WEBSITE_BASE_URL + dto.apkFile.trimStart('/')
                !dto.downloadPageUrl.isNullOrBlank() -> dto.downloadPageUrl.trim()
                else -> "${AppConfig.WEBSITE_BASE_URL}#download"
            }

            return AvailableAppUpdate(
                versionCode = dto.versionCode,
                versionName = dto.versionName.trim(),
                downloadUrl = resolvedUrl,
                sizeMb = dto.sizeMb,
                releaseNotes = dto.releaseNotes.filter { it.isNotBlank() }
            )
        }
    }
}
