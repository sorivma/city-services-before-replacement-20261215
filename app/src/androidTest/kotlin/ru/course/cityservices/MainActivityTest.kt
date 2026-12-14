package ru.course.cityservices

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @Test
    fun keepApplicationContainerWhenTheActivityIsRecreated() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var original: MainActivity
            lateinit var container: AppContainer
            scenario.onActivity { activity ->
                original = activity
                container = (activity.application as CityApplication).container
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                assertNotSame(original, activity)
                assertSame(container, (activity.application as CityApplication).container)
            }
        }
    }
}
