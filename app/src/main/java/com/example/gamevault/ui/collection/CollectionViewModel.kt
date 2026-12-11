package com.example.gamevault.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.gamevault.core.auth.SessionManager
import com.example.gamevault.core.network.RetrofitClient
import com.example.gamevault.data.collection.CollectionGameRequestDto
import com.example.gamevault.data.collection.CollectionRepository
import com.example.gamevault.data.collection.CollectionRequestDto
import com.example.gamevault.data.collection.CuratedCollectionDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CollectionUiState(
    val collections: List<CuratedCollectionDto> = emptyList(),
    val selected: CuratedCollectionDto? = null,
    val search: String = "",
    val category: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isAdmin: Boolean = false
)

class CollectionViewModel(
    private val repository: CollectionRepository,
    private val sessionManager: SessionManager
) : ViewModel() {
    private val _uiState = MutableStateFlow(CollectionUiState(isAdmin = sessionManager.currentSession?.isAdmin == true))
    val uiState: StateFlow<CollectionUiState> = _uiState.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            sessionManager.sessionFlow.collect { session ->
                _uiState.update { it.copy(isAdmin = session?.isAdmin == true) }
            }
        }
        load()
    }

    fun setSearch(value: String) {
        _uiState.update { it.copy(search = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch { delay(300); load() }
    }

    fun setCategory(value: String) {
        _uiState.update { it.copy(category = value) }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isAdmin = sessionManager.currentSession?.isAdmin == true) }
            repository.list(_uiState.value.search, _uiState.value.category).fold(
                onSuccess = { items -> _uiState.update { it.copy(collections = items, isLoading = false) } },
                onFailure = { error -> _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Gagal memuat koleksi.") } }
            )
        }
    }

    fun openDetail(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.detail(id).fold(
                onSuccess = { item -> _uiState.update { it.copy(selected = item, isLoading = false) } },
                onFailure = { error -> _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Gagal memuat detail koleksi.") } }
            )
        }
    }

    fun closeDetail() { _uiState.update { it.copy(selected = null, errorMessage = null) } }

    fun saveCollection(id: Int?, title: String, category: String, description: String, bannerUrl: String) {
        if (title.isBlank() || category.isBlank() || description.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Judul, kategori, dan deskripsi wajib diisi.") }; return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val request = CollectionRequestDto(title.trim(), category.trim(), description.trim(), bannerUrl.trim().ifBlank { null })
            val result = if (id == null) repository.create(request) else repository.update(id, request)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isSaving = false) }
                    if (id == null) load() else openDetail(id)
                },
                onFailure = { error -> _uiState.update { it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menyimpan koleksi.") } }
            )
        }
    }

    fun deleteCollection(id: Int) = mutate(action = { repository.delete(id) })

    fun addGame(collectionId: Int, rawgGameId: String, gameTitle: String, coverImage: String, note: String) {
        val gameId = rawgGameId.toIntOrNull()
        if (gameId == null || gameId <= 0 || gameTitle.isBlank()) {
            _uiState.update { it.copy(errorMessage = "ID dan judul game wajib valid.") }; return
        }
        mutate({ repository.addGame(collectionId, CollectionGameRequestDto(gameId, gameTitle.trim(), coverImage.trim().ifBlank { null }, note.trim().ifBlank { null })) }) {
            openDetail(collectionId)
        }
    }

    fun removeGame(collectionId: Int, entryId: Int) = mutate({ repository.removeGame(collectionId, entryId) }) { openDetail(collectionId) }

    private fun <T> mutate(action: suspend () -> Result<T>, onSuccess: () -> Unit = { load() }) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            action().fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false) }; onSuccess() },
                onFailure = { error -> _uiState.update { it.copy(isSaving = false, errorMessage = error.message ?: "Aksi gagal.") } }
            )
        }
    }

    companion object {
        fun factory(sessionManager: SessionManager = SessionManager.getInstance()): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = CollectionViewModel(
                    CollectionRepository(RetrofitClient.createCollectionApiService(sessionManager)), sessionManager
                ) as T
            }
    }
}
