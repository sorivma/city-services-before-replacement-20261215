package ru.course.cityservices

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.course.cityservices.ui.theme.CityServicesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as CityApplication).container
        setContent {
            CityServicesTheme {
                CityServicesApp(container.sessionFactory, container::screenFactory)
            }
        }
    }
}
