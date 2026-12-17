package com.fitvault.app.data.pro

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
import java.util.TimeZone
import com.fitvault.app.AppConfig
import com.fitvault.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale

data class ProState(
    val isPro: Boolean = false,
    val plan: String = "",
    val code: String = "",
    val expiresAtMs: Long = 0L
)

@Serializable
private data class ProCheckResponse(
    val ok: Boolean = false,
    val isPro: Boolean = false,
    val plan: String = "",
    val code: String = "",
    val expiresAtMs: Long = 0L,
    val error: String? = null
)

class ProManager(
    context: Context,
    private val okHttpClient: OkHttpClient,
    private val installIdProvider: () -> String
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("crinkle_pro_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _proState = MutableStateFlow(readSavedState())
    val proState: StateFlow<ProState> = _proState.asStateFlow()

    private fun readSavedState(): ProState {
        val active = prefs.getBoolean(KEY_IS_PRO, false)
        val plan = prefs.getString(KEY_PLAN, "") ?: ""
        val code = prefs.getString(KEY_CODE, "") ?: ""
        val exp = prefs.getLong(KEY_EXPIRES_MS, 0L)
        val valid = active && (exp == 0L || System.currentTimeMillis() < exp)
        return ProState(isPro = valid, plan = plan, code = code, expiresAtMs = exp)
    }

    fun isIndiaLocale(): Boolean {
        if (Locale.getDefault().country.equals("IN", ignoreCase = true)) return true
        val tz = TimeZone.getDefault().id
        if (tz == "Asia/Kolkata" || tz == "Asia/Calcutta") return true
        val tm = appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val simCountry = tm?.simCountryIso.orEmpty()
        val netCountry = tm?.networkCountryIso.orEmpty()
        return simCountry.equals("in", ignoreCase = true) || netCountry.equals("in", ignoreCase = true)
    }

    fun openDodoCheckout(context: Context, plan: String, isIndia: Boolean) {
        val uid = installIdProvider()
        val currency = if (isIndia) "INR" else "USD"
        val url = "${AppConfig.WEBSITE_BASE_URL}pro.html?plan=$plan&currency=$currency&uid=$uid"
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun handleDeepLink(uri: Uri?): Boolean {
        if (uri == null) return false
        if (uri.scheme == "crinkle" && uri.host == "unlock") {
            val code = uri.getQueryParameter("code")?.trim().orEmpty()
            if (code.startsWith("CRK-", ignoreCase = true) && code.length >= 10) {
                scope.launch {
                    activateWithCode(code)
                }
                return true
            }
        }
        return false
    }

    fun syncProStatusAsync() {
        val endpoint = BuildConfig.TELEMETRY_WEBHOOK_URL.trim()
        if (endpoint.isBlank()) return
        scope.launch {
            runCatching {
                val sep = if ('?' in endpoint) "&" else "?"
                val uid = URLEncoder.encode(installIdProvider(), "UTF-8")
                val savedCode = _proState.value.code.trim()
                val codeParam = if (savedCode.isNotBlank()) {
                    "&code=${URLEncoder.encode(savedCode, "UTF-8")}"
                } else {
                    ""
                }
                val url = "$endpoint${sep}action=checkPro&uid=$uid$codeParam"
                val req = Request.Builder().url(url).get().build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && body.isNotBlank()) {
                        val parsed = json.decodeFromString<ProCheckResponse>(body)
                        if (parsed.isPro && parsed.code.isNotBlank()) {
                            savePro(parsed.plan.ifBlank { "yearly" }, parsed.code, parsed.expiresAtMs)
                        } else if (parsed.ok && !parsed.isPro) {
                            clearPro()
                        }
                    }
                }
            }
        }
    }

    suspend fun activateWithCode(rawCode: String): Result<ProState> = withContext(Dispatchers.IO) {
        val code = rawCode.trim().uppercase()
        if (!code.startsWith("CRK-") || code.length < 10) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid Crinkle Pro code (CRK-...)"))
        }

        val endpoint = BuildConfig.TELEMETRY_WEBHOOK_URL.trim()
        if (endpoint.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Online Pro verification is not configured in this build."))
        }

        val remote = runCatching {
            val sep = if ('?' in endpoint) "&" else "?"
            val url = "$endpoint${sep}action=verifyCode&code=$code&uid=${installIdProvider()}"
            val req = Request.Builder().url(url).get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                json.decodeFromString<ProCheckResponse>(body)
            }
        }.getOrNull()

        if (remote != null) {
            return@withContext if (remote.isPro) {
                val saved = savePro(remote.plan.ifBlank { inferPlanFromCode(code) }, code, remote.expiresAtMs)
                Result.success(saved)
            } else {
                Result.failure(IllegalArgumentException(remote.error ?: "Code not found or expired."))
            }
        }

        Result.failure(IllegalStateException("Could not reach verification server. Check your internet connection and try again."))
    }

    private fun clearPro() {
        prefs.edit()
            .remove(KEY_IS_PRO)
            .remove(KEY_PLAN)
            .remove(KEY_CODE)
            .remove(KEY_EXPIRES_MS)
            .apply()
        _proState.value = ProState()
    }

    private fun inferPlanFromCode(code: String): String = when {
        code.startsWith("CRK-M-") -> "monthly"
        code.startsWith("CRK-L-") -> "lifetime"
        else -> "yearly"
    }

    private fun savePro(plan: String, code: String, expiresAtMs: Long): ProState {
        prefs.edit()
            .putBoolean(KEY_IS_PRO, true)
            .putString(KEY_PLAN, plan)
            .putString(KEY_CODE, code)
            .putLong(KEY_EXPIRES_MS, expiresAtMs)
            .apply()
        val next = ProState(isPro = true, plan = plan, code = code, expiresAtMs = expiresAtMs)
        _proState.value = next
        return next
    }

    companion object {
        private const val KEY_IS_PRO = "is_pro"
        private const val KEY_PLAN = "pro_plan"
        private const val KEY_CODE = "pro_code"
        private const val KEY_EXPIRES_MS = "pro_expires_ms"
    }
}
