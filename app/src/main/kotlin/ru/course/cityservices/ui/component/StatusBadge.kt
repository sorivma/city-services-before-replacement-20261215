package ru.course.cityservices.ui.component

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.course.cityservices.core.RequestStatus

@Composable
fun StatusBadge(status: RequestStatus) {
    val color = when (status) {
        RequestStatus.Known.CREATED -> Color(0xFF475569)
        RequestStatus.Known.ACCEPTED -> Color(0xFF15519C)
        RequestStatus.Known.IN_PROGRESS -> Color(0xFF854800)
        RequestStatus.Known.DONE -> Color(0xFF126644)
        is RequestStatus.Unknown -> Color(0xFF704396)
    }
    val label = when (status) {
        is RequestStatus.Unknown -> "Неизвестный статус «${status.raw}»"
        is RequestStatus.Known -> status.raw
    }
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.10f)) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = color)
    }
}
