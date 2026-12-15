package com.fitvault.app.data.analytics

import android.content.Context
import android.os.Build
import android.os.Bundle
import com.fitvault.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.util.UUID

@Serializable
data class TelemetryPayload(
    val type: String,
    val event: String,
    val installId: String,
    val appVersion: String,
    val deviceModel: String,
    val androidVersion: Int,
    val dateKey: String,
    val extraJson: String = "{}"
)

@Serializable
data class UserFeedbackPayload(
    val type: String = "feedback",
    val source: String = "android_app",
    val installId: String,
    val appVersion: String,
    val rating: Int,
    val category: String,
    val message: String,
    val contact: String = "",
    val deviceModel: String = ""
)

enum class FeedbackSubmissionOutcome {
    SENT_ONLINE,
    SAVED_LOCAL_NO_WEBHOOK,
    SAVED_LOCAL_RETRY_LATER
}

class AnalyticsAndFeedbackManager(
    context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("fitvault_telemetry", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val firebaseAnalyticsInstance: Any? by lazy {
        runCatching {
            val clazz = Class.forName("com.google.firebase.analytics.FirebaseAnalytics")
            val getInstance = clazz.getMethod("getInstance", Context::class.java)
            getInstance.invoke(null, appContext)
        }.getOrNull()
    }

    val installId: String
        get() {
            val existing = prefs.getString(KEY_INSTALL_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val created = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_INSTALL_ID, created).apply()
            return created
        }

    fun trackAppSessionAsync() {
        scope.launch {
            val nextOpens = prefs.getInt(KEY_APP_OPEN_COUNT, 0) + 1
            prefs.edit().putInt(KEY_APP_OPEN_COUNT, nextOpens).apply()
            val today = LocalDate.now().toString()
            val isFirstLaunch = !prefs.getBoolean(KEY_INSTALL_SENT, false)
            if (isFirstLaunch) {
                logFirebaseEvent("fitvault_first_install", mapOf("version" to BuildConfig.VERSION_NAME))
                val sent = sendTelemetryEvent("app_install", today)
                if (sent) {
                    prefs.edit().putBoolean(KEY_INSTALL_SENT, true).apply()
                }
            }

            val lastDay = prefs.getString(KEY_LAST_ACTIVE_DATE, null)
            if (lastDay != today) {
                logFirebaseEvent("fitvault_daily_active", mapOf("day" to today))
                val sent = sendTelemetryEvent("daily_active", today)
                if (sent || BuildConfig.TELEMETRY_WEBHOOK_URL.isBlank()) {
                    prefs.edit().putString(KEY_LAST_ACTIVE_DATE, today).apply()
                }
            }

            flushQueuedFeedback()
        }
    }

    fun trackEvent(eventName: String, params: Map<String, String> = emptyMap()) {
        scope.launch {
            logFirebaseEvent(eventName, params)
            val today = LocalDate.now().toString()
            val encodedParams = runCatching { json.encodeToString(params) }.getOrDefault("{}")
            sendTelemetryEvent(eventName, today, encodedParams)
        }
    }

    suspend fun submitFeedback(
        rating: Int,
        category: String,
        message: String,
        contact: String
    ): FeedbackSubmissionOutcome = withContext(Dispatchers.IO) {
        val safeRating = rating.coerceIn(1, 5)
        val cleanMsg = message.trim().ifBlank { "$safeRating/5 quick star rating" }

        val payload = UserFeedbackPayload(
            installId = installId,
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            rating = safeRating,
            category = category.trim().ifBlank { "General" },
            message = cleanMsg,
            contact = contact.trim(),
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        )

        logFirebaseEvent(
            "user_feedback_submitted",
            mapOf("rating" to payload.rating.toString(), "category" to payload.category)
        )

        val endpoint = BuildConfig.TELEMETRY_WEBHOOK_URL.trim()
        if (endpoint.isBlank()) {
            savePendingFeedback(payload)
            return@withContext FeedbackSubmissionOutcome.SAVED_LOCAL_NO_WEBHOOK
        }

        val ok = postJson(endpoint, json.encodeToString(payload))
        prefs.edit().putBoolean(KEY_FEEDBACK_SUBMITTED, true).apply()
        if (ok) {
            FeedbackSubmissionOutcome.SENT_ONLINE
        } else {
            savePendingFeedback(payload)
            FeedbackSubmissionOutcome.SAVED_LOCAL_RETRY_LATER
        }
    }

    private suspend fun sendTelemetryEvent(
        event: String,
        dateKey: String,
        extraJson: String = "{}"
    ): Boolean {
        val endpoint = BuildConfig.TELEMETRY_WEBHOOK_URL.trim()
        if (endpoint.isBlank()) return false
        val payload = TelemetryPayload(
            type = "telemetry",
            event = event,
            installId = installId,
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidVersion = Build.VERSION.SDK_INT,
            dateKey = dateKey,
            extraJson = extraJson
        )
        return postJson(endpoint, json.encodeToString(payload))
    }

    private fun logFirebaseEvent(name: String, params: Map<String, String>) {
        val instance = firebaseAnalyticsInstance ?: return
        runCatching {
            val bundle = Bundle().apply {
                params.forEach { (k, v) -> putString(k.take(40), v.take(100)) }
            }
            val method = instance.javaClass.getMethod("logEvent", String::class.java, Bundle::class.java)
            method.invoke(instance, name.take(40), bundle)
        }
    }

    private fun savePendingFeedback(payload: UserFeedbackPayload) {
        val existing = prefs.getStringSet(KEY_PENDING_FEEDBACK, emptySet()).orEmpty().toMutableSet()
        existing.add(json.encodeToString(payload))
        prefs.edit().putStringSet(KEY_PENDING_FEEDBACK, existing).apply()
    }

    private fun flushQueuedFeedback() {
        val endpoint = BuildConfig.TELEMETRY_WEBHOOK_URL.trim()
        if (endpoint.isBlank()) return
        val queued = prefs.getStringSet(KEY_PENDING_FEEDBACK, emptySet()).orEmpty()
        if (queued.isEmpty()) return
        val remaining = mutableSetOf<String>()
        for (raw in queued) {
            if (!postJson(endpoint, raw)) {
                remaining.add(raw)
            }
        }
        prefs.edit().putStringSet(KEY_PENDING_FEEDBACK, remaining).apply()
    }

    private fun postJson(url: String, bodyStr: String): Boolean {
        return runCatching {
            val payloadBytes = bodyStr.toByteArray(Charsets.UTF_8)
            val body = payloadBytes.toRequestBody("text/plain; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(url)
                .header("Content-Length", payloadBytes.size.toString())
                .post(body)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val respText = resp.body?.string().orEmpty()
                (resp.isSuccessful || resp.code in 300..399) &&
                    !respText.contains("<html", ignoreCase = true) &&
                    (respText.contains("\"ok\":true") || resp.code in 300..399)
            }
        }.getOrDefault(false)
    }

    fun shouldShowShareNudge(hasOutfits: Boolean): Boolean {
        if (!hasOutfits || prefs.getBoolean(KEY_SHARED_ONCE, false)) return false
        val opens = prefs.getInt(KEY_APP_OPEN_COUNT, 1)
        val dismissedAt = prefs.getLong(KEY_SHARE_DISMISSED_AT, 0L)
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        return opens >= 2 && (dismissedAt == 0L || System.currentTimeMillis() - dismissedAt > sevenDaysMs)
    }

    fun markOutfitShared() {
        prefs.edit().putBoolean(KEY_SHARED_ONCE, true).apply()
    }

    fun dismissShareNudge() {
        prefs.edit().putLong(KEY_SHARE_DISMISSED_AT, System.currentTimeMillis()).apply()
    }

    fun shouldShowFeedbackNudge(closetCount: Int): Boolean {
        if (prefs.getBoolean(KEY_FEEDBACK_SUBMITTED, false)) return false
        val opens = prefs.getInt(KEY_APP_OPEN_COUNT, 1)
        if (opens < 5 && closetCount < 10) return false
        val dismissedAt = prefs.getLong(KEY_FEEDBACK_DISMISSED_AT, 0L)
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        return dismissedAt == 0L || System.currentTimeMillis() - dismissedAt > thirtyDaysMs
    }

    fun dismissFeedbackNudge() {
        prefs.edit().putLong(KEY_FEEDBACK_DISMISSED_AT, System.currentTimeMillis()).apply()
    }

    companion object {
        private const val KEY_INSTALL_ID = "install_id"
        private const val KEY_INSTALL_SENT = "install_sent"
        private const val KEY_LAST_ACTIVE_DATE = "last_active_date"
        private const val KEY_PENDING_FEEDBACK = "pending_feedback"
        private const val KEY_APP_OPEN_COUNT = "app_open_count"
        private const val KEY_SHARED_ONCE = "shared_once"
        private const val KEY_SHARE_DISMISSED_AT = "share_dismissed_at"
        private const val KEY_FEEDBACK_SUBMITTED = "feedback_submitted"
        private const val KEY_FEEDBACK_DISMISSED_AT = "feedback_dismissed_at"
    }
}
