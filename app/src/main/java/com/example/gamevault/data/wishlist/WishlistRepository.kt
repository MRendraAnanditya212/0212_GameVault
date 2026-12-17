package com.example.gamevault.data.wishlist

import com.google.gson.annotations.SerializedName
import retrofit2.HttpException
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

data class WishlistItemDto(
    @SerializedName("id_wishlist") val id: Int,
    @SerializedName("user_id") val userId: Int,
    @SerializedName("rawg_game_id") val rawgGameId: Int,
    @SerializedName("game_title") val gameTitle: String,
    @SerializedName("cover_image") val coverImage: String? = null,
    @SerializedName("released_date") val releasedDate: String? = null,
    @SerializedName("metacritic_score") val metacriticScore: Int? = null,
    @SerializedName("priority_level") val priority: String = "MEDIUM",
    val notes: String? = null,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class WishlistListDto(val wishlists: List<WishlistItemDto> = emptyList())
data class WishlistEnvelope<T>(val status: String = "", val message: String? = null, val data: T? = null)
data class WishlistRequestDto(
    @SerializedName("rawg_game_id") val rawgGameId: Int? = null,
    @SerializedName("game_title") val gameTitle: String? = null,
    @SerializedName("cover_image") val coverImage: String? = null,
    @SerializedName("released_date") val releasedDate: String? = null,
    @SerializedName("metacritic_score") val metacriticScore: Int? = null,
    @SerializedName("priority_level") val priority: String,
    val notes: String? = null
)

interface WishlistApiService {
    @GET("v1/wishlists")
    suspend fun list(@Query("search") search: String?, @Query("priority") priority: String?): WishlistEnvelope<WishlistListDto>

    @POST("v1/wishlists")
    suspend fun create(@Body body: WishlistRequestDto): WishlistEnvelope<WishlistItemDto>

    @PUT("v1/wishlists/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: WishlistRequestDto): WishlistEnvelope<WishlistItemDto>

    @DELETE("v1/wishlists/{id}")
    suspend fun delete(@Path("id") id: Int): WishlistEnvelope<Unit>
}

class WishlistRepository(private val api: WishlistApiService) {
    suspend fun list(search: String, priority: String?): Result<List<WishlistItemDto>> = call {
        api.list(search.ifBlank { null }, priority).data?.wishlists.orEmpty()
    }
    suspend fun create(body: WishlistRequestDto): Result<WishlistItemDto> = call { api.create(body).data ?: error("Respons wishlist kosong.") }
    suspend fun update(id: Int, priority: String, notes: String): Result<WishlistItemDto> = call {
        api.update(id, WishlistRequestDto(priority = priority, notes = notes.trim().ifBlank { null })).data ?: error("Respons wishlist kosong.")
    }
    suspend fun delete(id: Int): Result<Unit> = call { api.delete(id); Unit }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: HttpException) {
        Result.failure(IllegalStateException(when (e.code()) {
            401 -> "Silakan masuk untuk membuka wishlist."
            403 -> "Item wishlist tersebut bukan milik akun ini."
            404 -> "Item wishlist tidak ditemukan."
            409 -> "Game sudah tersimpan di wishlist."
            else -> "Permintaan gagal (HTTP ${e.code()})."
        }, e))
    } catch (e: Exception) {
        Result.failure(e)
    }
}
