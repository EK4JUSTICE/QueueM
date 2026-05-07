package com.example.queuem.ui.theme.Notification

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.UUID

data class NotificationItem(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val type: QueueAlertState,
    val isRead: Boolean = false
)

sealed class QueueAlertState(
    val title: String,
    val message: String,
    val icon: ImageVector
) {
    data class PeopleAhead(val count: Int) : QueueAlertState(
        title = "Queue Update",
        message = "$count people ahead of you",
        icon = Icons.Default.Notifications
    )

    object YouAreNext : QueueAlertState(
        title = "Almost There!",
        message = "You are next in line. Please get ready.",
        icon = Icons.Default.Timer
    )

    object YourTurn : QueueAlertState(
        title = "It's Your Turn!",
        message = "Please proceed to the counter.",
        icon = Icons.Default.CheckCircle
    )

    object Delay : QueueAlertState(
        title = "Queue Delay",
        message = "There is a slight delay. Thank you for your patience.",
        icon = Icons.Default.Warning
    )
}
