package ru.course.cityservices.core

object RequestValidator {
    const val MIN_COMMENT_LENGTH = 10

    fun validateComment(comment: String): String? = when {
        comment.isBlank() -> "Комментарий не заполнен"
        comment.trim().length < MIN_COMMENT_LENGTH ->
            "Комментарий слишком короткий (минимум $MIN_COMMENT_LENGTH символов)"
        else -> null
    }

    fun validateAddress(address: String): String? = if (address.isBlank()) "Адрес не заполнен" else null

    fun validate(comment: String, address: String): List<String> =
        listOfNotNull(validateComment(comment), validateAddress(address))
}
