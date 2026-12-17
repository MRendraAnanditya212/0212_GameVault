package com.example.gamevault.core.network

import com.example.gamevault.BuildConfig
import com.example.gamevault.core.auth.AuthInterceptor
import com.example.gamevault.core.auth.SessionManager
import com.example.gamevault.core.auth.TokenAuthenticator
import com.example.gamevault.data.auth.BackendApiService
import com.example.gamevault.data.collection.CollectionApiService
import com.example.gamevault.data.review.ReviewApiService
import com.example.gamevault.data.wishlist.WishlistApiService
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private const val TIMEOUT_SECONDS = 20L

    private val rawgApiKeyInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val apiKey = BuildConfig.RAWG_API_KEY.trim()
        val updatedUrl = if (apiKey.isNotEmpty()) {
            originalRequest.url.newBuilder()
                .addQueryParameter("key", apiKey)
                .build()
        } else {
            originalRequest.url
        }

        val updatedRequest = originalRequest.newBuilder()
            .url(updatedUrl)
            .header("Accept", "application/json")
            .build()

        chain.proceed(updatedRequest)
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val rawgOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(rawgApiKeyInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    private val rawgRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.RAWG_BASE_URL)
            .client(rawgOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val rawgApiService: RawgApiService by lazy {
        rawgRetrofit.create(RawgApiService::class.java)
    }

    fun createBackendApiService(
        sessionManager: SessionManager = SessionManager.getInstance()
    ): BackendApiService {
        val backendClient = createBackendClient(sessionManager)

        return createBackendRetrofit(backendClient)
            .create(BackendApiService::class.java)
    }

    fun createCollectionApiService(
        sessionManager: SessionManager = SessionManager.getInstance()
    ): CollectionApiService = createBackendRetrofit(createBackendClient(sessionManager))
        .create(CollectionApiService::class.java)

    fun createReviewApiService(
        sessionManager: SessionManager = SessionManager.getInstance()
    ): ReviewApiService = createBackendRetrofit(createBackendClient(sessionManager))
        .create(ReviewApiService::class.java)

    fun createWishlistApiService(
        sessionManager: SessionManager = SessionManager.getInstance()
    ): WishlistApiService = createBackendRetrofit(createBackendClient(sessionManager))
        .create(WishlistApiService::class.java)

    private fun createBackendClient(sessionManager: SessionManager): OkHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .authenticator(TokenAuthenticator(sessionManager))
            .addInterceptor(loggingInterceptor)
            .connectTimeout(8L, TimeUnit.SECONDS)
            .readTimeout(10L, TimeUnit.SECONDS)
            .writeTimeout(10L, TimeUnit.SECONDS)
            .build()

    private fun createBackendRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
            .baseUrl(BuildConfig.BACKEND_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
}
