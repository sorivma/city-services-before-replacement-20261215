package ru.course.cityservices.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.course.cityservices.core.RequestDraft
import ru.course.cityservices.core.RequestService
import ru.course.cityservices.core.Session
import ru.course.cityservices.core.SubmitResult

data class RequestFormState(
    val sending: Boolean = false,
    val result: SubmitResult? = null
)

class RequestFormViewModel(
    private val session: Session,
    private val requests: RequestService
) : ViewModel() {
    private val state = MutableStateFlow(RequestFormState())
    val ui = state.asStateFlow()

    fun clearResult() {
        if (!state.value.sending) state.value = RequestFormState()
    }

    fun submit(draft: RequestDraft, allowDuplicate: Boolean = false) {
        if (state.value.sending) return
        viewModelScope.launch {
            state.value = RequestFormState(sending = true)
            try {
                val result = requests.submit(session, draft, allowDuplicate)
                state.update { it.copy(result = result) }
            } finally {
                state.update { it.copy(sending = false) }
            }
        }
    }
}
