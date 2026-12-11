package com.example.gamevault.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.gamevault.core.auth.SessionManager
import com.example.gamevault.core.auth.UserSession
import com.example.gamevault.core.network.RetrofitClient
import com.example.gamevault.data.auth.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val session: UserSession? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AuthViewModel(
    private val repository: AuthRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState(session = sessionManager.currentSession))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.sessionFlow.collect { activeSession ->
                _uiState.update { it.copy(session = activeSession) }
            }
        }
    }

    fun login(email: String, password: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            repository.login(email, password).fold(
                onSuccess = { session ->
                    _uiState.update {
                        it.copy(
                            session = session,
                            isLoading = false,
                            errorMessage = null,
                            infoMessage = "Selamat datang kembali, ${session.gamerTag} (${session.role})"
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal melakukan autentikasi."
                        )
                    }
                }
            )
        }
    }

    fun register(
        namaLengkap: String,
        gamerTag: String,
        email: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            repository.register(namaLengkap, gamerTag, email, password).fold(
                onSuccess = { session ->
                    _uiState.update {
                        it.copy(
                            session = session,
                            isLoading = false,
                            errorMessage = null,
                            infoMessage = "Akun ${session.gamerTag} (${session.role}) berhasil dibuat."
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal mendaftarkan akun."
                        )
                    }
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.logout()
            _uiState.update {
                AuthUiState(
                    session = null,
                    isLoading = false,
                    infoMessage = "Sesi JWT telah diakhiri."
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    companion object {
        fun factory(
            sessionManager: SessionManager = SessionManager.getInstance()
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AuthRepository(
                    apiService = RetrofitClient.createBackendApiService(sessionManager),
                    sessionManager = sessionManager
                )
                return AuthViewModel(repo, sessionManager) as T
            }
        }
    }
}
