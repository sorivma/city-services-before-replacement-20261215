package ru.course.cityservices.analytic

import android.util.Log
import ru.course.cityservices.core.Analytics

class AnalyticsTracker(
    private val writeEvent: (String) -> Unit = { event -> Log.d("CityAnalytics", event) },
) : Analytics {
    override fun track(event: String) = writeEvent(event)
}
