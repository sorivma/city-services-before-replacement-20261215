package ru.course.cityservices.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.course.cityservices.ui.HistoryUiState

@Composable
fun NotificationsScreen(
    state: HistoryUiState,
    error: String?,
    markRead: (Long) -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Уведомления", style = MaterialTheme.typography.headlineMedium) }
        if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (state.readError != null) item {
            Text(state.readError, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRetry) { Text("Повторить") }
        }
        if (error != null) item { Text(error, color = MaterialTheme.colorScheme.error) }
        if (!state.loading && state.notices.isEmpty() && state.readError == null) item {
            Text("Здесь появятся сообщения об изменении статуса заявки.")
        }
        items(state.notices, key = { it.id }) { notice ->
            Surface(
                shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(),
                color = if (notice.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(notice.text, fontWeight = if (notice.read) FontWeight.Normal else FontWeight.SemiBold)
                    Text(notice.time, style = MaterialTheme.typography.bodySmall)
                    if (!notice.read) TextButton(onClick = { markRead(notice.id) }) {
                        Text("Отметить как прочитанное")
                    }
                }
            }
        }
    }
}
