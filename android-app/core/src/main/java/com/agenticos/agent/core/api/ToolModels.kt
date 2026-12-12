package com.agenticos.agent.core.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Represents a tool call from the LLM.
 *
 * Part of the core API, extracted from models.Models for clean separation.
 */
@Serializable
data class ToolCall(
    val tool: String,
    val params: JsonObject,
    val speak: String? = null,
) {
    companion object {
        @Suppress("MaxLineLength")
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(raw: String) = json.decodeFromString(ToolCall.serializer(), raw)

        fun toJson(call: ToolCall) = json.encodeToString(ToolCall.serializer(), call)

        @Suppress("MaxLineLength")
        fun listFromJson(raw: String): List<ToolCall> = json.decodeFromString(ListSerializer(ToolCall.serializer()), raw)

        @Suppress("MaxLineLength")
        fun listToJson(calls: List<ToolCall>) = json.encodeToString(ListSerializer(ToolCall.serializer()), calls)
    }
}

/**
 * Result returned by executing a tool.
 *
 * Part of the core API, extracted from models.Models for clean separation.
 */
@Serializable
data class ToolResult(
    val tool: String,
    val success: Boolean,
    val data: JsonObject? = null,
    val error: String? = null,
    val needsFollowUp: Boolean = false,
    val summary: String? = null,
)
