package com.example.gamevault.data.collection

import com.google.gson.annotations.SerializedName
import retrofit2.HttpException
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

data class CollectionGameDto(
    @SerializedName("id_entry") val idEntry: Int,
    @SerializedName("rawg_game_id") val rawgGameId: Int,
    @SerializedName("game_title") val gameTitle: String,
    @SerializedName("cover_image") val coverImage: String? = null,
    @SerializedName("curator_note") val curatorNote: String? = null
)

data class CuratedCollectionDto(
    @SerializedName("id_collection") val id: Int,
    val title: String,
    @SerializedName("category_tag") val category: String,
    val description: String,
    @SerializedName("banner_url") val bannerUrl: String? = null,
    @SerializedName("created_by") val createdBy: Int = 0,
    @SerializedName("curator_name") val curatorName: String = "",
    @SerializedName("game_count") val gameCount: Int = 0,
    val games: List<CollectionGameDto> = emptyList()
)

data class CollectionListDto(val collections: List<CuratedCollectionDto> = emptyList())
data class CollectionEnvelope<T>(val status: String = "", val message: String? = null, val data: T? = null)
data class CollectionRequestDto(
    val title: String,
    @SerializedName("category_tag") val category: String,
    val description: String,
    @SerializedName("banner_url") val bannerUrl: String?
)
data class CollectionGameRequestDto(
    @SerializedName("rawg_game_id") val rawgGameId: Int,
    @SerializedName("game_title") val gameTitle: String,
    @SerializedName("cover_image") val coverImage: String? = null,
    @SerializedName("curator_note") val curatorNote: String? = null
)

interface CollectionApiService {
    @GET("v1/collections")
    suspend fun list(@Query("search") search: String?, @Query("category") category: String?): CollectionEnvelope<CollectionListDto>

    @GET("v1/collections/{id}")
    suspend fun detail(@Path("id") id: Int): CollectionEnvelope<CuratedCollectionDto>

    @POST("v1/collections")
    suspend fun create(@Body body: CollectionRequestDto): CollectionEnvelope<CuratedCollectionDto>

    @PUT("v1/collections/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: CollectionRequestDto): CollectionEnvelope<CuratedCollectionDto>

    @DELETE("v1/collections/{id}")
    suspend fun delete(@Path("id") id: Int): CollectionEnvelope<Unit>

    @POST("v1/collections/{id}/games")
    suspend fun addGame(@Path("id") id: Int, @Body body: CollectionGameRequestDto): CollectionEnvelope<CollectionGameDto>

    @DELETE("v1/collections/{id}/games/{entryId}")
    suspend fun removeGame(@Path("id") id: Int, @Path("entryId") entryId: Int): CollectionEnvelope<Unit>
}

class CollectionRepository(private val api: CollectionApiService) {
    suspend fun list(search: String, category: String): Result<List<CuratedCollectionDto>> = call {
        api.list(search.ifBlank { null }, category.ifBlank { null }).data?.collections.orEmpty()
    }

    suspend fun detail(id: Int): Result<CuratedCollectionDto> = call { api.detail(id).data ?: error("Detail koleksi kosong.") }
    suspend fun create(body: CollectionRequestDto): Result<CuratedCollectionDto> = call { api.create(body).data ?: error("Respons koleksi kosong.") }
    suspend fun update(id: Int, body: CollectionRequestDto): Result<CuratedCollectionDto> = call { api.update(id, body).data ?: error("Respons koleksi kosong.") }
    suspend fun delete(id: Int): Result<Unit> = call { api.delete(id); Unit }
    suspend fun addGame(id: Int, body: CollectionGameRequestDto): Result<CollectionGameDto> = call { api.addGame(id, body).data ?: error("Respons game kosong.") }
    suspend fun removeGame(id: Int, entryId: Int): Result<Unit> = call { api.removeGame(id, entryId); Unit }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: HttpException) {
        Result.failure(IllegalStateException(when (e.code()) {
            401 -> "Silakan masuk untuk mengakses koleksi."
            403 -> "Aksi ini hanya tersedia untuk ADMIN."
            404 -> "Koleksi tidak ditemukan."
            409 -> "Game tersebut sudah ada di koleksi."
            else -> "Permintaan gagal (HTTP ${e.code()})."
        }, e))
    } catch (e: Exception) {
        Result.failure(e)
    }
}
