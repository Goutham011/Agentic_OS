package com.agenticos.agent.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.agenticos.agent.utils.JsonProvider
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// ===========================================================
// ROOM ENTITIES
// ===========================================================

@Serializable
@Entity(tableName = "automation_rules")
data class AutomationRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerType: String,
    // JSON string for trigger params
    val triggerData: String = "",
    // JSON string of action list
    val actionsJson: String = "[]",
    val enabled: Boolean = true,
    // For TIME-based triggers
    val cronExpression: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        fun fromJson(json: String): AutomationRule = JsonProvider.json.decodeFromString(AutomationRule.serializer(), json)

        fun toJson(rule: AutomationRule): String = JsonProvider.json.encodeToString(AutomationRule.serializer(), rule)
    }
}

@Serializable
@Entity(tableName = "conversation_memory")
data class ConversationMemory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userText: String,
    val agentResponse: String,
    val toolCallsJson: String,
    val timestamp: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "user_preferences")
data class UserPreference(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

// ===========================================================
// DOMAIN MODELS (Not Room entities)
//
// ToolCall, ToolResult, and LLMResponse have been moved to
// :core module (com.agenticos.agent.core.api) for clean separation.
// Type aliases below ensure backward-compatible imports work.
// ===========================================================

@Serializable
data class TriggerSpec(
    val type: TriggerType,
    val cronExpression: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int? = null,
    val notificationPackage: String? = null,
    val notificationTextContains: String? = null,
    val batteryThreshold: Int? = null,
    val wifiSsid: String? = null,
) {
    companion object {
        fun fromJson(json: String): TriggerSpec = JsonProvider.json.decodeFromString(TriggerSpec.serializer(), json)

        fun toJson(spec: TriggerSpec): String = JsonProvider.json.encodeToString(TriggerSpec.serializer(), spec)
    }
}

@Serializable
data class ActionSpec(
    val tool: String,
    val params: JsonObject,
) {
    companion object {
        fun fromJson(json: String): ActionSpec = JsonProvider.json.decodeFromString(ActionSpec.serializer(), json)

        fun toJson(spec: ActionSpec): String = JsonProvider.json.encodeToString(ActionSpec.serializer(), spec)
    }
}

@Serializable
data class RecognitionResult(
    val text: String,
    val confidence: Float,
    val isFinal: Boolean,
    val alternatives: List<String> = emptyList(),
    val needsRepeat: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

@Serializable
data class VoiceProfile(
    val userId: String,
    val customVocabulary: List<String>,
    val aliases: Map<String, String>,
)

enum class TriggerType {
    TIME,
    LOCATION_ENTER,
    LOCATION_EXIT,
    MISSED_CALL,
    NOTIFICATION,
    BATTERY_LOW,
    WIFI_CONNECTED,
    WIFI_DISCONNECTED,
}

@Serializable
data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: String? = null,
)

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

typealias ToolParams = Map<String, String>

// Backward-compatible aliases for types moved to :core module
typealias ToolCall = com.agenticos.agent.core.api.ToolCall
typealias ToolResult = com.agenticos.agent.core.api.ToolResult
typealias LLMResponse = com.agenticos.agent.core.api.LLMResponse
