package ru.course.cityservices.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.course.cityservices.core.RefreshCoordinator
import ru.course.cityservices.core.Session
import ru.course.cityservices.core.SessionRepository

data class SessionUiState(
    val restoring: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val refreshError: String? = null
)

class SessionViewModel(
    private val sessions: SessionRepository,
    coordinator: RefreshCoordinator,
    active: Flow<Boolean>
) : ViewModel() {
    val session = sessions.session
    private val state = MutableStateFlow(SessionUiState())
    val ui = state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val error = sessions.restore()
                state.update { it.copy(error = error) }
            } finally {
                state.update { it.copy(restoring = false) }
            }
        }
        viewModelScope.launch {
            coordinator.run(active, ::reportRefresh)
        }
    }

    fun reportRefresh(owner: Session, error: String?) {
        if (owner == session.value) state.update { it.copy(refreshError = error) }
    }

    fun login(name: String, password: String) = changeSession {
        if (name.isBlank() || password.isBlank()) "Введите имя пользователя и пароль."
        else sessions.login(name, password)
    }

    fun logout() = changeSession { sessions.logout() }

    private fun changeSession(action: suspend () -> String?) {
        if (state.value.busy || state.value.restoring) return
        viewModelScope.launch {
            state.value = SessionUiState(restoring = false, busy = true)
            try {
                val error = action()
                state.update { it.copy(error = error) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }
}
