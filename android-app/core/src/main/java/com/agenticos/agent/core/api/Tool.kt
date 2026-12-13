package com.agenticos.agent.core.api

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Represents a tool that can be invoked by the agent.
 *
 * Tools are the bridge between natural language commands and device actions.
 * Implementations live in :app and depend on the core module.
 *
 * Hilt provides ToolRegistry as a singleton with all registered tools.
 */
interface Tool {
    val name: String
    val description: String
    val parametersSchema: String
    val requiresConfirmation: Boolean
    val requiredPermissions: List<String>

    suspend fun execute(params: Map<String, String>): ToolResult
}

/**
 * Base implementation for Tool with common pattern scaffolding.
 *
 * Extend this class rather than implementing Tool directly; it provides
 * context switching and parameter-to-JSON helpers.
 */
@Suppress("TooGenericExceptionCaught")
abstract class BaseTool(
    override val name: String,
    override val description: String,
    override val parametersSchema: String,
    override val requiresConfirmation: Boolean = false,
    override val requiredPermissions: List<String> = emptyList(),
) : Tool {
    override suspend fun execute(params: Map<String, String>): ToolResult {
        return try {
            doExecute(params)
        } catch (e: RuntimeException) {
            ToolResult(name, false, error = e.message)
        } catch (e: Exception) {
            ToolResult(name, false, error = e.message)
        }
    }

    protected abstract suspend fun doExecute(params: Map<String, String>): ToolResult

    protected fun Map<String, String>.toJsonObject(): JsonObject {
        val map = mutableMapOf<String, kotlinx.serialization.json.JsonElement>()
        forEach { (k, v) -> map[k] = JsonPrimitive(v) }
        return JsonObject(map)
    }

    /** Convert Map<String, Any> to JsonObject, serializing values as JSON primitives */
    protected fun Map<String, Any>.toJsonObjectAny(): JsonObject {
        val map = mutableMapOf<String, kotlinx.serialization.json.JsonElement>()
        forEach { (k, v) ->
            map[k] =
                when (v) {
                    is String -> JsonPrimitive(v)
                    is Number -> JsonPrimitive(v)
                    is Boolean -> JsonPrimitive(v)
                    is List<*> -> kotlinx.serialization.json.JsonArray(v.map { it as Any }.map { toJsonElement(it) })
                    else -> JsonPrimitive(v.toString())
                }
        }
        return JsonObject(map)
    }

    private fun toJsonElement(value: Any?): kotlinx.serialization.json.JsonElement =
        when (value) {
            is String -> JsonPrimitive(value)
            is Number -> JsonPrimitive(value)
            is Boolean -> JsonPrimitive(value)
            is List<*> -> kotlinx.serialization.json.JsonArray(value.map { toJsonElement(it) })
            null -> kotlinx.serialization.json.JsonNull
            else -> JsonPrimitive(value.toString())
        }
}
