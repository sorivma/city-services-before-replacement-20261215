package ru.course.cityservices

import android.app.Application
import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.map
import ru.course.cityservices.analytic.AnalyticsTracker
import ru.course.cityservices.core.RefreshCoordinator
import ru.course.cityservices.core.RequestService
import ru.course.cityservices.core.Session
import ru.course.cityservices.core.SessionManager
import ru.course.cityservices.data.CityApiAdapter
import ru.course.cityservices.network.FakeApi
import ru.course.cityservices.storage.AppDatabase
import ru.course.cityservices.storage.DataStoreSessionStore
import ru.course.cityservices.storage.RoomRequestsRepository
import ru.course.cityservices.ui.CatalogViewModel
import ru.course.cityservices.ui.HistoryViewModel
import ru.course.cityservices.ui.RequestFormViewModel
import ru.course.cityservices.ui.SessionViewModel
import kotlin.time.Clock

class CityApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    private val clock = Clock.System
    private val startedAt = clock.now()
    private val api = CityApiAdapter(FakeApi())
    private val store = RoomRequestsRepository(AppDatabase.open(context), demoServerStartedAt = startedAt)
    private val analytics = AnalyticsTracker()
    private val sessions = SessionManager(api, DataStoreSessionStore(context), store, analytics)
    private val requests = RequestService(sessions, api, store, analytics, clock)
    private val coordinator = RefreshCoordinator(sessions, requests)
    private val active = ProcessLifecycleOwner.get().lifecycle.currentStateFlow.map {
        it.isAtLeast(Lifecycle.State.STARTED)
    }

    val sessionFactory = viewModelFactory {
        initializer { SessionViewModel(sessions, coordinator, active) }
    }

    fun screenFactory(session: Session) = viewModelFactory {
        initializer { CatalogViewModel(api) }
        initializer { HistoryViewModel(session, requests, clock) }
        initializer { RequestFormViewModel(session, requests) }
    }
}
