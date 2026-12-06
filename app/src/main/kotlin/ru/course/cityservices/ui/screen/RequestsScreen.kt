package ru.course.cityservices.ui.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ru.course.cityservices.R
import ru.course.cityservices.core.RequestStatus
import ru.course.cityservices.ui.HistoryUiState
import ru.course.cityservices.ui.RequestUiModel
import ru.course.cityservices.ui.component.StatusBadge

@Composable
fun RequestsScreen(state: HistoryUiState, refreshing: Boolean, error: String?, onRefresh: () -> Unit) {
    var archive by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var showAttempts by rememberSaveable { mutableStateOf(false) }
    val rows = remember(state.requests, filter, archive) {
        state.requests.filter { it.archived == archive && (filter == null || it.status.raw == filter) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Мои заявки", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = onRefresh, enabled = !refreshing) {
                Icon(painterResource(R.drawable.ic_refresh), "Обновить заявки")
            }
        }
        if (state.loading || refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        (state.readError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(filter == null, { filter = null }, label = { Text("Все") })
            RequestStatus.Known.entries.forEach { status ->
                FilterChip(filter == status.raw, { filter = status.raw }, label = { Text(status.raw) })
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.requests.any { it.archived }) item {
                TextButton(onClick = { archive = !archive; filter = null }) {
                    Text(if (archive) "К текущим заявкам" else "Открыть архив")
                }
                if (archive) Text("Здесь хранятся записи прежних версий и запусков. Их номера могут совпадать с текущими.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (!archive && state.attempts.isNotEmpty()) item {
                Surface(
                    onClick = { showAttempts = !showAttempts },
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Без ответа сервера (${state.attempts.size})", style = MaterialTheme.typography.titleSmall)
                        Text("Проверьте список перед повторной отправкой.", style = MaterialTheme.typography.bodySmall)
                        Text(if (showAttempts) "Скрыть попытки" else "Показать попытки",
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (showAttempts && !archive) items(state.attempts, key = { it.id }) {
                Text("${it.comment}\n${it.address} · ${it.time}", style = MaterialTheme.typography.bodyMedium)
            }
            if (rows.isEmpty() && !state.loading && state.readError == null) item {
                Text(if (filter == null) "Заявок пока нет." else "Заявок с таким статусом нет.")
            }
            items(rows, key = { it.key }) { RequestCard(it) }
        }
    }
}

@Composable
private fun RequestCard(request: RequestUiModel) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(request.heading, style = MaterialTheme.typography.titleMedium)
            StatusBadge(request.status)
            Text(request.description)
            Text(request.address, style = MaterialTheme.typography.bodyMedium)
            Text(request.time, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
