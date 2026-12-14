package ru.course.cityservices

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.course.cityservices.core.Session
import ru.course.cityservices.ui.*
import ru.course.cityservices.ui.screen.*

private enum class Page(val label: String, val icon: Int) {
    CATALOG("Услуги", R.drawable.ic_catalog),
    HISTORY("Мои заявки", R.drawable.ic_requests),
    NOTICES("Уведомления", R.drawable.ic_bell)
}

@Composable
fun CityServicesApp(
    sessionFactory: ViewModelProvider.Factory,
    screenFactory: (Session) -> ViewModelProvider.Factory
) {
    val account: SessionViewModel = viewModel(factory = sessionFactory)
    val state by account.ui.collectAsStateWithLifecycle()
    val current by account.session.collectAsStateWithLifecycle()
    val session = current
    when {
        state.restoring -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        session == null -> LoginScreen(state, account::login)
        else -> key(session.generation) {
            val factory = remember(session) { screenFactory(session) }
            MainScreens(session, account, state, factory)
        }
    }
}

@Composable
private fun MainScreens(
    session: Session,
    account: SessionViewModel,
    state: SessionUiState,
    factory: ViewModelProvider.Factory
) {
    // При выходе Android очищает модели экранов этой сессии и отменяет их задачи.
    val owner = rememberViewModelStoreOwner(defaultFactory = factory)
    val catalog: CatalogViewModel = viewModel(owner)
    val history: HistoryViewModel = viewModel(owner)
    val form: RequestFormViewModel = viewModel(owner)
    val services by catalog.ui.collectAsStateWithLifecycle()
    val data by history.ui.collectAsStateWithLifecycle()
    val refreshing by history.refreshing.collectAsStateWithLifecycle()
    val noticeError by history.noticeError.collectAsStateWithLifecycle()
    val request by form.ui.collectAsStateWithLifecycle()

    var page by rememberSaveable { mutableStateOf(Page.CATALOG) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = services.services.find { it.id == selectedId }

    fun closeForm(destination: Page) {
        if (request.sending) return
        selectedId = null
        form.clearResult()
        page = destination
    }

    BackHandler(enabled = selected != null || page != Page.CATALOG) {
        closeForm(Page.CATALOG)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (selected == null) {
                NavigationBar {
                    Page.entries.forEach { item ->
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            label = { Text(item.label) },
                            icon = {
                                BadgedBox(badge = {
                                    if (item == Page.NOTICES && data.unread > 0) {
                                        Badge { Text(data.unread.toString()) }
                                    }
                                }) { Icon(painterResource(item.icon), contentDescription = null) }
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if (selected != null) {
                ServiceDetailScreen(
                    selected, request, form::submit, form::clearResult,
                    onBack = { closeForm(Page.CATALOG) },
                    onHistory = { closeForm(Page.HISTORY) }
                )
            } else when (page) {
                Page.CATALOG -> ServicesScreen(
                    session.user.displayName, services, catalog::load,
                    onOpen = { selectedId = it.id }, onLogout = account::logout
                )
                Page.HISTORY -> RequestsScreen(
                    data, refreshing, state.refreshError,
                    onRefresh = { history.refresh(account::reportRefresh) }
                )
                Page.NOTICES -> NotificationsScreen(
                    data, noticeError, history::markRead,
                    onRetry = { history.refresh(account::reportRefresh) }
                )
            }
        }
    }
}
