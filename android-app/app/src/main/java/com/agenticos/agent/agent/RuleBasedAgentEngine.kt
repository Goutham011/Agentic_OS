package com.agenticos.agent.agent

import com.agenticos.agent.core.api.AgentEngine
import com.agenticos.agent.core.api.CommandResult
import com.agenticos.agent.core.api.LLMManager
import com.agenticos.agent.core.api.LLMResponse
import com.agenticos.agent.core.api.Tool
import com.agenticos.agent.core.api.ToolCall
import com.agenticos.agent.tools.ToolRegistry
import java.util.concurrent.atomic.AtomicReference

/**
 * Prototype [AgentEngine] that uses [RuleBasedLLMManager] for command
 * interpretation and [ToolRegistry] for tool execution.
 *
 * ARC-3: Decouples the agent loop from the Android service, making it
 * unit-testable without Android instrumentation.
 *
 * @param llmManager Infers tool calls from natural language input
 * @param toolRegistry Executes tool calls with permission enforcement
 */
class RuleBasedAgentEngine(
    private val llmManager: LLMManager,
    private val toolRegistry: ToolRegistry,
) : AgentEngine {
    private val pendingCall = AtomicReference<ToolCall?>(null)

    override suspend fun processCommand(
        userText: String,
        context: Map<String, Any>,
    ): CommandResult = handleLlmResponse(llmManager.inferWithContext(userText, context))

    private suspend fun handleLlmResponse(response: LLMResponse): CommandResult =
        when (response.tool) {
            null ->
                CommandResult(
                    toolCall = null,
                    speak = response.speak ?: "I didn't understand that. Try: open app, send text, or search the web.",
                    needsInternet = false,
                )
            else -> handleToolCall(response)
        }

    private suspend fun handleToolCall(response: LLMResponse): CommandResult =
        when (val tool = toolRegistry.get(response.tool!!)) {
            null ->
                CommandResult(
                    toolCall =
                        ToolCall(
                            tool = response.tool!!,
                            params = response.params ?: kotlinx.serialization.json.JsonObject(emptyMap()),
                            speak = response.speak,
                        ),
                    speak = "I don't know how to do \"${response.tool}\" yet.",
                    requiresConfirmation = false,
                    success = false,
                )
            else -> executeOrStore(tool, response)
        }

    private suspend fun executeOrStore(
        tool: Tool,
        response: LLMResponse,
    ): CommandResult =
        when (tool.requiresConfirmation) {
            true -> {
                val call =
                    ToolCall(
                        tool = response.tool!!,
                        params = response.params ?: kotlinx.serialization.json.JsonObject(emptyMap()),
                        speak = response.speak,
                    )
                pendingCall.set(call)
                CommandResult(
                    toolCall = call,
                    speak = call.speak ?: "Please confirm this action",
                    requiresConfirmation = true,
                )
            }
            false -> {
                val call =
                    ToolCall(
                        tool = response.tool!!,
                        params = response.params ?: kotlinx.serialization.json.JsonObject(emptyMap()),
                        speak = response.speak,
                    )
                val result = toolRegistry.execute(call)
                CommandResult(
                    toolCall = call,
                    speak = call.speak ?: result.summary ?: result.error ?: "Done",
                    needsInternet = response.needsInternet,
                    result = result,
                    success = result.success,
                )
            }
        }

    override suspend fun confirmPending(confirmed: Boolean): CommandResult {
        val call = pendingCall.getAndSet(null)

        if (call == null) {
            return CommandResult.failure("No pending action to confirm.")
        }

        if (!confirmed) {
            return CommandResult(
                toolCall = call,
                speak = "Action cancelled.",
                success = false,
            )
        }

        val result = toolRegistry.execute(call)
        return CommandResult(
            toolCall = call,
            speak = call.speak ?: result.summary ?: result.error ?: "Done",
            result = result,
            success = result.success,
        )
    }

    override fun hasPendingConfirmation(): Boolean = pendingCall.get() != null

    override fun cancelPending() {
        pendingCall.set(null)
    }
}
