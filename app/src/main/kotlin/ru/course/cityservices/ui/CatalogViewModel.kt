package ru.course.cityservices.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.course.cityservices.core.CatalogRepository
import ru.course.cityservices.core.Service

data class CatalogUiState(
    val services: List<Service> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

class CatalogViewModel(private val catalog: CatalogRepository) : ViewModel() {
    private val state = MutableStateFlow(CatalogUiState())
    val ui = state.asStateFlow()

    init { load() }

    fun load() {
        if (state.value.loading) return
        viewModelScope.launch {
            state.update { it.copy(loading = true, error = null) }
            try {
                val services = catalog.loadServices()
                state.update { it.copy(services = services) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                state.update { it.copy(error = "Не удалось загрузить каталог. Повторите попытку.") }
            } finally {
                state.update { it.copy(loading = false) }
            }
        }
    }
}
