package ru.course.cityservices.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.course.cityservices.core.Service
import ru.course.cityservices.ui.CatalogUiState
import ru.course.cityservices.ui.component.ServiceCard

@Composable
fun ServicesScreen(
    displayName: String,
    state: CatalogUiState,
    reload: () -> Unit,
    onOpen: (Service) -> Unit,
    onLogout: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF104D4F), contentColor = Color.White) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(displayName, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = onLogout) { Text("Выйти", color = Color(0xFFC9F2E7)) }
                    }
                    Text("Городские услуги", style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold)
                    Text("Выберите услугу, чтобы отправить заявку.",
                        Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        when {
            state.loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            state.error != null -> item {
                Text(state.error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = reload) { Text("Загрузить ещё раз") }
            }
            state.services.isEmpty() -> item { Text("В каталоге пока нет услуг.") }
        }
        items(state.services, key = { it.id }) { service ->
            ServiceCard(service) { onOpen(service) }
        }
    }
}
