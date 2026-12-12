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
}
