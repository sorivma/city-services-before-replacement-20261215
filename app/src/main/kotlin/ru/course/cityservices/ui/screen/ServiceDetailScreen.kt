package ru.course.cityservices.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ru.course.cityservices.R
import ru.course.cityservices.core.RequestDraft
import ru.course.cityservices.core.RequestValidator
import ru.course.cityservices.core.Service
import ru.course.cityservices.core.SubmitResult
import ru.course.cityservices.ui.RequestFormState

@Composable
fun ServiceDetailScreen(
    service: Service,
    state: RequestFormState,
    submit: (RequestDraft, Boolean) -> Unit,
    clear: () -> Unit,
    onBack: () -> Unit,
    onHistory: () -> Unit
) {
    var comment by rememberSaveable(service.id) { mutableStateOf("") }
    var address by rememberSaveable(service.id) { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val result = state.result
    val invalid = result is SubmitResult.Invalid
    fun send(confirmed: Boolean) {
        focus.clearFocus()
        submit(RequestDraft(service.id, comment, address), confirmed)
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextButton(onClick = onBack, enabled = !state.sending) {
            Icon(painterResource(R.drawable.ic_back), null)
            Spacer(Modifier.width(8.dp))
            Text("К услугам")
        }
        Text(service.title, style = MaterialTheme.typography.headlineMedium)
        Text(service.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            comment, { comment = it; clear() }, Modifier.fillMaxWidth(),
            label = { Text("Комментарий") }, minLines = 3, maxLines = 7,
            supportingText = { Text("Не менее ${RequestValidator.MIN_COMMENT_LENGTH} символов") },
            enabled = !state.sending, shape = RoundedCornerShape(14.dp),
            isError = invalid && RequestValidator.validateComment(comment) != null
        )
        OutlinedTextField(
            address, { address = it; clear() }, Modifier.fillMaxWidth(),
            label = { Text("Улица и дом") }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            enabled = !state.sending, shape = RoundedCornerShape(14.dp),
            isError = invalid && RequestValidator.validateAddress(address) != null
        )
        val error = when (result) {
            is SubmitResult.Invalid -> result.errors.joinToString("\n")
            SubmitResult.NotSent -> "Не удалось записать попытку. Приложение не отправило заявку."
            SubmitResult.Busy -> "Дождитесь окончания предыдущей отправки."
            SubmitResult.SessionExpired -> "Войдите снова."
            else -> null
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)

        Button(
            onClick = { send(false) }, enabled = !state.sending,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) { Text(if (state.sending) "Отправляем…" else "Отправить заявку") }
    }

    when (result) {
        SubmitResult.DuplicateWarning -> AlertDialog(
            onDismissRequest = clear,
            title = { Text("Отправить ещё раз?") },
            text = { Text("Сервер мог принять прошлую заявку. Повторная отправка может создать дубликат.") },
            confirmButton = { TextButton(onClick = { send(true) }) { Text("Отправить повторно") } },
            dismissButton = { TextButton(onClick = clear) { Text("Отмена") } }
        )
        SubmitResult.OutcomeUnknown -> AlertDialog(
            onDismissRequest = clear,
            title = { Text("Сервер не ответил") },
            text = { Text("Сервер мог принять заявку. Проверьте историю. Повторная отправка может создать дубликат.") },
            confirmButton = { Button(onClick = onHistory) { Text("Мои заявки") } },
            dismissButton = { TextButton(onClick = clear) { Text("К форме") } }
        )
        is SubmitResult.ConfirmedWithLocalError -> AlertDialog(
            onDismissRequest = onHistory,
            title = { Text("Заявка №${result.serverId} принята") },
            text = { Text("Не удалось сохранить заявку на устройстве. Обновите историю. Повторно отправлять заявку не нужно.") },
            confirmButton = { Button(onClick = onHistory) { Text("Мои заявки") } }
        )
        is SubmitResult.Confirmed -> LaunchedEffect(state.sending) {
            if (!state.sending) onHistory()
        }
        else -> Unit
    }
}
