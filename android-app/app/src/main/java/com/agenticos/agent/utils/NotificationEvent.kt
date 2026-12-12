package com.agenticos.agent.utils

import kotlinx.serialization.Serializable

/**
 * Represents a notification event captured by NotificationListenerService.
 * Used for processing and forwarding notification data to the agent.
 */
@Serializable
data class NotificationEvent(
    val packageName: String,
    val title: String? = null,
    val text: String? = null,
    val bigText: String? = null,
    val summaryText: String? = null,
    val isCall: Boolean = false,
    val isSms: Boolean = false,
    val sender: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)
