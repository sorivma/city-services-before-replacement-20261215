package ru.course.cityservices.core

/** Доступ к буферу ограничен блокировкой сессии. При выходе буфер удаляется. */
internal class Confirmations {
    private val pending = mutableMapOf<String, Request>()

    suspend fun confirm(requests: RequestsRepository, operationId: String, request: Request): SubmitResult {
        attempt { requests.confirm(operationId, request) }.getOrElse {
            pending[operationId] = request
            return SubmitResult.ConfirmedWithLocalError(request.id)
        }
        return SubmitResult.Confirmed(request.id)
    }

    /** Повторяем только локальную запись. Повторного вызова API нет. */
    suspend fun savePending(requests: RequestsRepository) {
        val entries = pending.iterator()
        while (entries.hasNext()) {
            val (operationId, request) = entries.next()
            requests.confirm(operationId, request)
            entries.remove()
        }
    }
}
