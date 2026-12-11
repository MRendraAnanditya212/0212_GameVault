package com.example.gamevault.core.auth

import android.content.Context
import android.content.SharedPreferences
import com.example.gamevault.BuildConfig
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route

data class UserSession(
    val idUser: Int,
    val namaLengkap: String,
    val email: String,
    val gamerTag: String,
    val role: String,
    val accessToken: String,
    val refreshToken: String
) {
    val isAdmin: Boolean
        get() = role.equals("ADMIN", ignoreCase = true)
}

class SessionManager(context: Context? = null) {

    private val prefs: SharedPreferences? = context?.applicationContext
        ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _sessionFlow = MutableStateFlow(loadFromPrefs())
    val sessionFlow: StateFlow<UserSession?> = _sessionFlow.asStateFlow()

    val currentSession: UserSession?
        get() = _sessionFlow.value

    fun saveSession(session: UserSession) {
        prefs?.edit()?.apply {
            putInt(KEY_USER_ID, session.idUser)
            putString(KEY_NAMA, session.namaLengkap)
            putString(KEY_EMAIL, session.email)
            putString(KEY_GAMER_TAG, session.gamerTag)
            putString(KEY_ROLE, session.role)
            putString(KEY_ACCESS_TOKEN, session.accessToken)
            putString(KEY_REFRESH_TOKEN, session.refreshToken)
            apply()
        }
        _sessionFlow.value = session
    }

    fun updateTokens(accessToken: String, refreshToken: String) {
        val existing = _sessionFlow.value ?: return
        saveSession(existing.copy(accessToken = accessToken, refreshToken = refreshToken))
    }

    fun clearSession() {
        prefs?.edit()?.clear()?.apply()
        _sessionFlow.value = null
    }

    private fun loadFromPrefs(): UserSession? {
        val storage = prefs ?: return null
        val accessToken = storage.getString(KEY_ACCESS_TOKEN, null) ?: return null
        val refreshToken = storage.getString(KEY_REFRESH_TOKEN, null) ?: return null
        val email = storage.getString(KEY_EMAIL, null) ?: return null
        return UserSession(
            idUser = storage.getInt(KEY_USER_ID, 0),
            namaLengkap = storage.getString(KEY_NAMA, "Gamer") ?: "Gamer",
            email = email,
            gamerTag = storage.getString(KEY_GAMER_TAG, "Gamer") ?: "Gamer",
            role = storage.getString(KEY_ROLE, "USER") ?: "USER",
            accessToken = accessToken,
            refreshToken = refreshToken
        )
    }

    companion object {
        private const val PREFS_NAME = "gamevault_jwt_session"
        private const val KEY_USER_ID = "id_user"
        private const val KEY_NAMA = "nama_lengkap"
        private const val KEY_EMAIL = "email"
        private const val KEY_GAMER_TAG = "gamer_tag"
        private const val KEY_ROLE = "role"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"

        @Volatile
        private var instance: SessionManager? = null

        fun getInstance(context: Context? = null): SessionManager {
            return instance ?: synchronized(this) {
                instance ?: SessionManager(context).also {
                    if (context != null) {
                        instance = it
                    }
                }
            }
        }
    }
}

class AuthInterceptor(
    private val sessionManager: SessionManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = sessionManager.currentSession?.accessToken
        val request = if (!token.isNullOrBlank() && original.header("Authorization") == null) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

class TokenAuthenticator(
    private val sessionManager: SessionManager
) : Authenticator {

    private val gson = Gson()
    private val refreshClient = OkHttpClient()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null
        val refreshToken = sessionManager.currentSession?.refreshToken ?: return null
        if (refreshToken.startsWith("local_demo_")) return null

        synchronized(this) {
            val payloadJson = gson.toJson(mapOf("refresh_token" to refreshToken))
            val requestBody = payloadJson.toRequestBody("application/json".toMediaType())
            val refreshRequest = Request.Builder()
                .url("${BuildConfig.BACKEND_BASE_URL}auth/refresh")
                .post(requestBody)
                .build()

            return try {
                refreshClient.newCall(refreshRequest).execute().use { refreshResponse ->
                    if (!refreshResponse.isSuccessful) {
                        sessionManager.clearSession()
                        return null
                    }
                    val bodyStr = refreshResponse.body?.string().orEmpty()
                    val parsed = gson.fromJson(bodyStr, RefreshResponseEnvelope::class.java)
                    val newAccess = parsed?.data?.accessToken
                    val newRefresh = parsed?.data?.refreshToken
                    if (newAccess.isNullOrBlank() || newRefresh.isNullOrBlank()) {
                        sessionManager.clearSession()
                        return null
                    }
                    sessionManager.updateTokens(newAccess, newRefresh)
                    response.request.newBuilder()
                        .header("Authorization", "Bearer $newAccess")
                        .build()
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private data class RefreshResponseEnvelope(
        @SerializedName("data") val data: RefreshData? = null
    )

    private data class RefreshData(
        @SerializedName("access_token") val accessToken: String? = null,
        @SerializedName("refresh_token") val refreshToken: String? = null
    )
}
