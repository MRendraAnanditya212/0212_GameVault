package com.example.gamevault.data.review

import com.google.gson.annotations.SerializedName
import retrofit2.HttpException
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

data class GameReviewDto(
    @SerializedName("id_review") val id: Int,
    @SerializedName("user_id") val userId: Int,
    @SerializedName("rawg_game_id") val rawgGameId: Int,
    @SerializedName("game_title") val gameTitle: String,
    @SerializedName("rating_score") val ratingScore: Double,
    @SerializedName("play_status") val playStatus: String,
    @SerializedName("review_text") val reviewText: String,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = "",
    @SerializedName("gamer_tag") val gamerTag: String = ""
)

data class ReviewListDto(val reviews: List<GameReviewDto> = emptyList())
data class ReviewEnvelope<T>(val status: String = "", val message: String? = null, val data: T? = null)
data class ReviewRequestDto(
    @SerializedName("rawg_game_id") val rawgGameId: Int,
    @SerializedName("game_title") val gameTitle: String,
    @SerializedName("rating_score") val ratingScore: Double,
    @SerializedName("play_status") val playStatus: String,
    @SerializedName("review_text") val reviewText: String
)

interface ReviewApiService {
    @GET("v1/reviews")
    suspend fun list(
        @Query("search") search: String?,
        @Query("play_status") playStatus: String?,
        @Query("rawg_game_id") rawgGameId: Int?,
        @Query("mine") mine: Boolean?
    ): ReviewEnvelope<ReviewListDto>

    @POST("v1/reviews")
    suspend fun create(@Body body: ReviewRequestDto): ReviewEnvelope<GameReviewDto>

    @PUT("v1/reviews/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: ReviewRequestDto): ReviewEnvelope<GameReviewDto>

    @DELETE("v1/reviews/{id}")
    suspend fun delete(@Path("id") id: Int): ReviewEnvelope<Unit>
}

class ReviewRepository(private val api: ReviewApiService) {
    suspend fun list(search: String, status: String?, gameId: Int?, mine: Boolean): Result<List<GameReviewDto>> = call {
        api.list(search.ifBlank { null }, status, gameId, mine.takeIf { it }).data?.reviews.orEmpty()
    }
    suspend fun create(body: ReviewRequestDto): Result<GameReviewDto> = call { api.create(body).data ?: error("Respons ulasan kosong.") }
    suspend fun update(id: Int, body: ReviewRequestDto): Result<GameReviewDto> = call { api.update(id, body).data ?: error("Respons ulasan kosong.") }
    suspend fun delete(id: Int): Result<Unit> = call { api.delete(id); Unit }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: HttpException) {
        Result.failure(IllegalStateException(when (e.code()) {
            401 -> "Silakan masuk untuk mengakses ulasan."
            403 -> "Anda tidak memiliki izin untuk mengubah ulasan ini."
            404 -> "Ulasan tidak ditemukan."
            409 -> "Anda sudah memberi ulasan untuk game ini."
            else -> "Permintaan gagal (HTTP ${e.code()})."
        }, e))
    } catch (e: Exception) {
        Result.failure(e)
    }
}
