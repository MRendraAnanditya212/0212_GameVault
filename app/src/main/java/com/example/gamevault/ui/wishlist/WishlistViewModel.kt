package com.example.gamevault.ui.wishlist

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.gamevault.core.auth.SessionManager
import com.example.gamevault.core.network.RetrofitClient
import com.example.gamevault.data.storage.PdfPagePreview
import com.example.gamevault.data.storage.WishlistReportFile
import com.example.gamevault.data.storage.WishlistReportManager
import com.example.gamevault.data.wishlist.WishlistItemDto
import com.example.gamevault.data.wishlist.WishlistRepository
import com.example.gamevault.data.wishlist.WishlistRequestDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WishlistUiState(
    val items: List<WishlistItemDto> = emptyList(),
    val search: String = "",
    val priority: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isExporting: Boolean = false,
    val isLoadingReport: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val sessionAvailable: Boolean = false,
    val reports: List<WishlistReportFile> = emptyList(),
    val selectedReport: WishlistReportFile? = null,
    val preview: PdfPagePreview? = null
)

class WishlistViewModel(
    private val repository: WishlistRepository,
    private val reportManager: WishlistReportManager,
    private val sessionManager: SessionManager
) : ViewModel() {
    private val _uiState = MutableStateFlow(WishlistUiState(sessionAvailable = sessionManager.currentSession != null))
    val uiState: StateFlow<WishlistUiState> = _uiState.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            sessionManager.sessionFlow.collect { session ->
                _uiState.update { it.copy(sessionAvailable = session != null) }
            }
        }
        load()
        loadReports()
    }

    fun setSearch(value: String) {
        _uiState.update { it.copy(search = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch { delay(300); load() }
    }

    fun setPriority(value: String?) {
        _uiState.update { it.copy(priority = value) }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.list(_uiState.value.search, _uiState.value.priority).fold(
                onSuccess = { items -> _uiState.update { it.copy(items = items, isLoading = false) } },
                onFailure = { error -> _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Gagal memuat wishlist.") } }
            )
        }
    }

    fun save(
        existing: WishlistItemDto?, rawgGameId: String, title: String, cover: String,
        releasedDate: String, metacritic: String, priority: String, notes: String
    ) {
        if (priority !in PRIORITIES || notes.length > 1000) {
            _uiState.update { it.copy(errorMessage = "Pilih prioritas yang valid dan batasi catatan hingga 1000 karakter.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = if (existing == null) {
                val id = rawgGameId.toIntOrNull()
                val score = metacritic.toIntOrNull()
                if (id == null || id <= 0 || title.isBlank() || (metacritic.isNotBlank() && (score == null || score !in 0..100))) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = "ID, judul game, atau skor Metacritic tidak valid.") }
                    return@launch
                }
                repository.create(WishlistRequestDto(id, title.trim(), cover.trim().ifBlank { null }, releasedDate.trim().ifBlank { null }, score, priority, notes.trim().ifBlank { null }))
            } else {
                repository.update(existing.id, priority, notes)
            }
            result.fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, errorMessage = null, snackbarMessage = if (existing == null) "Game ditambahkan ke wishlist." else "Wishlist diperbarui.") }; load() },
                onFailure = { error -> _uiState.update { it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menyimpan wishlist.") } }
            )
        }
    }

    fun delete(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.delete(id).fold(
                onSuccess = { _uiState.update { it.copy(isSaving = false, snackbarMessage = "Game dihapus dari wishlist.") }; load() },
                onFailure = { error -> _uiState.update { it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menghapus wishlist.") } }
            )
        }
    }

    fun exportReport() {
        val gamerTag = sessionManager.currentSession?.gamerTag ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null, snackbarMessage = null) }
            repository.list("", null).fold(
                onSuccess = { allItems ->
                    try {
                        val report = reportManager.export(allItems, gamerTag)
                        _uiState.update { it.copy(isExporting = false, snackbarMessage = "PDF tersimpan: ${report.file.name}") }
                        loadReports()
                        openReport(report)
                    } catch (error: Exception) {
                        _uiState.update { it.copy(isExporting = false, errorMessage = error.message ?: "Gagal membuat PDF.") }
                    }
                },
                onFailure = { error -> _uiState.update { it.copy(isExporting = false, errorMessage = error.message ?: "Gagal mengambil wishlist terbaru.") } }
            )
        }
    }

    fun loadReports() {
        viewModelScope.launch {
            try {
                val reports = reportManager.listReports()
                _uiState.update { it.copy(reports = reports) }
            } catch (error: Exception) {
                _uiState.update { it.copy(errorMessage = error.message ?: "Gagal membaca riwayat PDF.") }
            }
        }
    }

    fun openReport(report: WishlistReportFile, pageIndex: Int = 0) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingReport = true, selectedReport = report, errorMessage = null) }
            try {
                val preview = reportManager.render(report.file, pageIndex)
                _uiState.update { it.copy(isLoadingReport = false, preview = preview) }
            } catch (error: Exception) {
                _uiState.update { it.copy(isLoadingReport = false, preview = null, errorMessage = error.message ?: "Gagal membuka PDF.") }
            }
        }
    }

    fun closeReport() { _uiState.update { it.copy(selectedReport = null, preview = null) } }

    fun setReportPage(pageIndex: Int) {
        _uiState.value.selectedReport?.let { openReport(it, pageIndex) }
    }

    fun consumeMessage() { _uiState.update { it.copy(snackbarMessage = null) } }

    companion object {
        private val PRIORITIES = setOf("HIGH", "MEDIUM", "LOW")
        fun factory(context: Context, sessionManager: SessionManager = SessionManager.getInstance()): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = WishlistViewModel(
                    WishlistRepository(RetrofitClient.createWishlistApiService(sessionManager)),
                    WishlistReportManager(context.applicationContext), sessionManager
                ) as T
            }
    }
}
