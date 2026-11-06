package ru.course.cityservices.core

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlin.time.Duration.Companion.seconds

class RefreshCoordinator(
    private val sessions: SessionRepository,
    private val service: RequestService
) {
    suspend fun run(active: Flow<Boolean>, onResult: (Session, String?) -> Unit = { _, _ -> }) {
        combine(active, sessions.session) { foreground, session -> session.takeIf { foreground } }
            .distinctUntilChanged()
            .collectLatest { session ->
                if (session == null) return@collectLatest
                while (currentCoroutineContext().isActive) {
                    val error = service.refresh(session)
                    if (sessions.session.value == session) onResult(session, error)
                    delay(30.seconds)
                }
            }
    }
}
