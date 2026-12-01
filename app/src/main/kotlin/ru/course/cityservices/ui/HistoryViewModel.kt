package ru.course.cityservices.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.course.cityservices.core.OperationState
import ru.course.cityservices.core.Request
import ru.course.cityservices.core.RequestOrigin
import ru.course.cityservices.core.RequestService
import ru.course.cityservices.core.RequestStatus
import ru.course.cityservices.core.Session
import ru.course.cityservices.util.TimeFormat
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class RequestUiModel(
    val key: String,
    val heading: String,
    val description: String,
    val address: String,
    val time: String,
    val status: RequestStatus,
    val archived: Boolean
)

data class NoticeUiModel(val id: Long, val text: String, val time: String, val read: Boolean)
data class AttemptUiModel(val id: String, val comment: String, val address: String, val time: String)

data class HistoryUiState(
    val requests: List<RequestUiModel> = emptyList(),
    val notices: List<NoticeUiModel> = emptyList(),
    val attempts: List<AttemptUiModel> = emptyList(),
    val readError: String? = null,
    val loading: Boolean = true
) {
    val unread = notices.count { !it.read }
}

class HistoryViewModel(
    private val session: Session,
    private val service: RequestService,
    private val clock: Clock
) : ViewModel() {
    private val reload = MutableStateFlow(0)
    private val markingError = MutableStateFlow<String?>(null)
    private val updating = MutableStateFlow(false)

    private val minutes = flow {
        while (true) {
            emit(Unit)
            delay(1.minutes)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val ui = reload.flatMapLatest {
        combine(
            service.observeRequests(session),
            service.observeNotifications(session),
            service.observeOperations(session),
            minutes
        ) { rows, notifications, operations, _ ->
            val now = clock.now()
            HistoryUiState(
                requests = requestCards(rows, now),
                notices = notifications.map {
                    NoticeUiModel(it.id, it.text, TimeFormat.relative(it.createdAt, now), it.isRead)
                },
                attempts = operations.filter { it.state == OperationState.OUTCOME_UNKNOWN }.map {
                    AttemptUiModel(it.operationId, it.draft.comment, it.draft.address,
                        TimeFormat.relative(it.createdAt, now))
                },
                loading = false
            )
        }.catch {
            emit(HistoryUiState(loading = false, readError = "Не удалось прочитать историю."))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    val refreshing = updating.asStateFlow()
    val noticeError = markingError.asStateFlow()

    fun markRead(id: Long) {
        viewModelScope.launch { markingError.value = service.markRead(session, id) }
    }

    fun refresh(report: (Session, String?) -> Unit) {
        if (updating.value) return
        viewModelScope.launch {
            updating.value = true
            try {
                if (ui.value.readError != null) reload.update { it + 1 }
                report(session, service.refresh(session))
            } finally {
                updating.value = false
            }
        }
    }
}

internal fun requestCards(rows: List<Request>, now: Instant): List<RequestUiModel> {
    // При повторном запуске FakeApi может выдать тот же номер в то же время.
    // SQL упорядочивает такие записи по уникальному ключу архива.
    val occurrences = mutableMapOf<String, Int>()
    return rows.map { row ->
        val key = "${row.origin}/${row.id}/${row.createdAt}"
        val number = occurrences.getOrDefault(key, 0)
        occurrences[key] = number + 1
        row.toUiModel("$key/$number", TimeFormat.relative(row.createdAt, now))
    }
}

private fun Request.toUiModel(key: String, time: String) = RequestUiModel(
        key = key,
        heading = when (origin) {
            RequestOrigin.SERVER -> "Заявка №$id"
            RequestOrigin.LEGACY -> "Старая запись №$id"
            RequestOrigin.ARCHIVED -> "Архивная заявка №$id"
        },
        description = comment,
        address = address.ifBlank { "Адрес не указан" },
        time = time,
        status = status,
        archived = origin != RequestOrigin.SERVER
    )
