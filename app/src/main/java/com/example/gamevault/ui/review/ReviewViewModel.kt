package com.example.gamevault.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.gamevault.core.auth.SessionManager
import com.example.gamevault.core.network.RetrofitClient
import com.example.gamevault.data.review.GameReviewDto
import com.example.gamevault.data.review.ReviewRepository
import com.example.gamevault.data.review.ReviewRequestDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewUiState(
    val reviews: List<GameReviewDto> = emptyList(),
    val search: String = "",
    val status: String? = null,
    val mine: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val currentUserId: Int? = null,
    val isAdmin: Boolean = false
)

class ReviewViewModel(
    private val repository: ReviewRepository,
    private val sessionManager: SessionManager,
    private val gameId: Int?
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReviewUiState(
        currentUserId = sessionManager.currentSession?.idUser,
        isAdmin = sessionManager.currentSession?.isAdmin == true
    ))
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            sessionManager.sessionFlow.collect { session ->
                _uiState.update { it.copy(currentUserId = session?.idUser, isAdmin = session?.isAdmin == true) }
            }
        }
        load()
    }

    fun setSearch(value: String) {
        _uiState.update { it.copy(search = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch { delay(300); load() }
    }
    fun setStatus(value: String?) { _uiState.update { it.copy(status = value) }; load() }
    fun setMine(value: Boolean) { _uiState.update { it.copy(mine = value) }; load() }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, currentUserId = sessionManager.currentSession?.idUser, isAdmin = sessionManager.currentSession?.isAdmin == true) }
            repository.list(_uiState.value.search, _uiState.value.status, gameId, _uiState.value.mine).fold(
                onSuccess = { items -> _uiState.update { it.copy(reviews = items, isLoading = false) } },
                onFailure = { error -> _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Gagal memuat ulasan.") } }
            )
        }
    }

    fun save(id: Int?, rawgGameId: String, gameTitle: String, rating: String, status: String, text: String) {
        val game = rawgGameId.toIntOrNull()
        val score = rating.toDoubleOrNull()
        if (game == null || game <= 0 || gameTitle.isBlank() || score == null || score !in 1.0..5.0 ||
            status !in setOf("PLAYING", "COMPLETED", "DROPPED") || text.trim().length < 5) {
            _uiState.update { it.copy(errorMessage = "Lengkapi game, rating 1–5, status, dan ulasan minimal 5 karakter.") }; return
        }
        val request = ReviewRequestDto(game, gameTitle.trim(), score, status, text.trim())
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            (if (id == null) repository.create(request) else repository.update(id, request)).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false) }; load() },
                onFailure = { error -> _uiState.update { it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menyimpan ulasan.") } }
            )
        }
    }

    fun delete(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.delete(id).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false) }; load() },
                onFailure = { error -> _uiState.update { it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menghapus ulasan.") } }
            )
        }
    }

    companion object {
        fun factory(gameId: Int?, sessionManager: SessionManager = SessionManager.getInstance()): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = ReviewViewModel(
                    ReviewRepository(RetrofitClient.createReviewApiService(sessionManager)), sessionManager, gameId
                ) as T
            }
    }
}
