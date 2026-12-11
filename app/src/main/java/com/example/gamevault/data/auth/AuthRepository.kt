package com.example.gamevault.data.auth

import com.example.gamevault.core.auth.SessionManager
import com.example.gamevault.core.auth.UserSession
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.io.IOException

data class ApiEnvelope<T>(
    @SerializedName("status") val status: String = "",
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: T? = null
)

data class AuthUserDto(
    @SerializedName("id_user") val idUser: Int = 0,
    @SerializedName("nama_lengkap") val namaLengkap: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("gamer_tag") val gamerTag: String = "",
    @SerializedName("role") val role: String = "USER"
)

data class AuthTokensDataDto(
    @SerializedName("user") val user: AuthUserDto? = null,
    @SerializedName("access_token") val accessToken: String = "",
    @SerializedName("refresh_token") val refreshToken: String = ""
)

data class LoginRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class RegisterRequestDto(
    @SerializedName("nama_lengkap") val namaLengkap: String,
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("gamer_tag") val gamerTag: String,
    @SerializedName("role") val role: String = "USER"
)

interface BackendApiService {
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequestDto): ApiEnvelope<AuthTokensDataDto>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): ApiEnvelope<AuthTokensDataDto>

    @POST("auth/logout")
    suspend fun logout(): ApiEnvelope<Unit>

    @GET("auth/me")
    suspend fun getProfile(): ApiEnvelope<AuthUserDto>
}

class AuthRepository(
    private val apiService: BackendApiService,
    private val sessionManager: SessionManager
) {

    suspend fun login(email: String, password: String): Result<UserSession> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email dan password wajib diisi."))
        }

        return try {
            val response = apiService.login(LoginRequestDto(cleanEmail, password))
            val authData = response.data
                ?: return Result.failure(IllegalStateException(response.message ?: "Login gagal."))
            val user = authData.user
                ?: return Result.failure(IllegalStateException("Data profil pengguna tidak valid."))

            val session = UserSession(
                idUser = user.idUser,
                namaLengkap = user.namaLengkap,
                email = user.email,
                gamerTag = user.gamerTag,
                role = user.role.uppercase(),
                accessToken = authData.accessToken,
                refreshToken = authData.refreshToken
            )
            sessionManager.saveSession(session)
            Result.success(session)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: HttpException) {
            val msg = when (e.code()) {
                401 -> "Email atau password tidak sesuai."
                else -> "Login gagal (HTTP ${e.code()})."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: IOException) {
            // Fallback ke akun seed PostgreSQL lokal jika backend Node.js belum dinyalakan
            val fallbackSession = tryOfflineSeedLogin(cleanEmail, password)
            if (fallbackSession != null) {
                sessionManager.saveSession(fallbackSession)
                Result.success(fallbackSession)
            } else {
                Result.failure(
                    IOException(
                        "Server PostgreSQL API belum aktif. Gunakan akun demo (admin@gamevault.id / rendra@gamevault.id) atau nyalakan gamevault-api.",
                        e
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Terjadi kesalahan saat login.", e))
        }
    }

    suspend fun register(
        namaLengkap: String,
        gamerTag: String,
        email: String,
        password: String
    ): Result<UserSession> {
        if (namaLengkap.isBlank() || gamerTag.isBlank() || email.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Seluruh kolom registrasi wajib diisi."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password minimal 6 karakter."))
        }

        return try {
            val response = apiService.register(
                RegisterRequestDto(
                    namaLengkap = namaLengkap.trim(),
                    email = email.trim().lowercase(),
                    password = password,
                    gamerTag = gamerTag.trim(),
                    role = "USER"
                )
            )
            val authData = response.data
                ?: return Result.failure(IllegalStateException(response.message ?: "Registrasi gagal."))
            val user = authData.user
                ?: return Result.failure(IllegalStateException("Respons pengguna tidak ditemukan."))

            val session = UserSession(
                idUser = user.idUser,
                namaLengkap = user.namaLengkap,
                email = user.email,
                gamerTag = user.gamerTag,
                role = user.role.uppercase(),
                accessToken = authData.accessToken,
                refreshToken = authData.refreshToken
            )
            sessionManager.saveSession(session)
            Result.success(session)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: HttpException) {
            val msg = when (e.code()) {
                409 -> "Email atau Gamer Tag sudah terdaftar."
                else -> "Registrasi gagal (HTTP ${e.code()})."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (_: IOException) {
            val offlineSession = UserSession(
                idUser = (100..999).random(),
                namaLengkap = namaLengkap.trim(),
                email = email.trim().lowercase(),
                gamerTag = gamerTag.trim(),
                role = "USER",
                accessToken = "local_demo_access_${System.currentTimeMillis()}",
                refreshToken = "local_demo_refresh_${System.currentTimeMillis()}"
            )
            sessionManager.saveSession(offlineSession)
            Result.success(offlineSession)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Terjadi kesalahan registrasi.", e))
        }
    }

    suspend fun logout() {
        try {
            apiService.logout()
        } catch (_: Exception) {
            // Abaikan error jaringan saat logout, tetap hapus sesi JWT lokal
        } finally {
            sessionManager.clearSession()
        }
    }

    private fun tryOfflineSeedLogin(email: String, password: String): UserSession? {
        if (password.length < 6) return null
        return when (email) {
            "admin@gamevault.id" -> UserSession(
                idUser = 1,
                namaLengkap = "Rendra Admin",
                email = "admin@gamevault.id",
                gamerTag = "VaultMaster_Rendra",
                role = "ADMIN",
                accessToken = "local_demo_jwt_admin_access",
                refreshToken = "local_demo_jwt_admin_refresh"
            )
            "rendra@gamevault.id" -> UserSession(
                idUser = 2,
                namaLengkap = "Rendra Gamer",
                email = "rendra@gamevault.id",
                gamerTag = "RendraPlays",
                role = "USER",
                accessToken = "local_demo_jwt_user_access",
                refreshToken = "local_demo_jwt_user_refresh"
            )
            else -> null
        }
    }
}
