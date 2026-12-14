package ru.course.cityservices.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Возвращает ошибку стадии, но не превращает отмену в результат операции. */
internal suspend inline fun <T> attempt(action: () -> T): Result<T> = try {
    Result.success(action())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    currentCoroutineContext().ensureActive()
    Result.failure(failure)
}

internal suspend fun Analytics.record(event: String) {
    // Сбой аналитики не меняет результат завершённой операции.
    attempt { track(event) }
}

sealed interface SubmitResult {
    data class Invalid(val errors: List<String>) : SubmitResult
    data object NotSent : SubmitResult
    data object DuplicateWarning : SubmitResult
    data object OutcomeUnknown : SubmitResult
    data object SessionExpired : SubmitResult
    data object Busy : SubmitResult
    data class Confirmed(val serverId: Long) : SubmitResult
    data class ConfirmedWithLocalError(val serverId: Long) : SubmitResult
}
