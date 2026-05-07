package com.example.queuem.data.model

import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

data class QueueRequest(
    var id: String = "",
    @get:PropertyName("user_id") @set:PropertyName("user_id") var userId: String = "",
    @get:PropertyName("user_name") @set:PropertyName("user_name") var userName: String = "",
    @get:PropertyName("location_name") @set:PropertyName("location_name") var locationName: String = "",
    @get:PropertyName("service_name") @set:PropertyName("service_name") var serviceName: String = "",
    var status: String = "pending", // pending, waiting, serving, completed, cancelled
    @get:PropertyName("ticket_number") @set:PropertyName("ticket_number") var ticketNumber: String? = null,
    @get:PropertyName("estimated_wait_time") @set:PropertyName("estimated_wait_time") var estimatedWaitTime: String? = null,
    @get:PropertyName("current_serving") @set:PropertyName("current_serving") var currentServing: String? = null,
    @ServerTimestamp @get:PropertyName("created_at") @set:PropertyName("created_at") var timestamp: Date? = null
)
