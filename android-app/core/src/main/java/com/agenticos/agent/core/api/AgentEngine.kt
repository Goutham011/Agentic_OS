package com.agenticos.agent.core.api

/**
 * Agent engine: the business-logic layer that decouples
 * [AgentForegroundService] from command execution details.
 *
 * ARC-3: The service delegates all command processing to an
 * [AgentEngine] implementation, making the service a thin
 * Android lifecycle wrapper.
 *
 * Implementations:
 * - [RuleBasedAgentEngine] (in :app) — prototype, rule-based command matching
 * - [LLMAgentEngine] (future) — MediaPipe LLM-based inference
 */
interface AgentEngine {
    /**
     * Process a user command, potentially invoking tools.
     *
     * @param userText The user's input (voice-transcribed or text)
     * @param context Map of device context: "screen", "notifications", etc.
     * @return Result containing tool call (if any), text to speak, and execution outcome
     */
    suspend fun processCommand(
        userText: String,
        context: Map<String, Any>,
    ): CommandResult

    /**
     * Confirm or cancel a pending tool call.
     *
     * @param confirmed true if user approved, false if rejected
     * @return Result of the execution or rejection
     */
    suspend fun confirmPending(confirmed: Boolean): CommandResult

    /**
     * Check if there's a pending tool call awaiting confirmation.
     */
    fun hasPendingConfirmation(): Boolean

    /**
     * Cancel any pending tool call (user said "cancel" or no response).
     */
    fun cancelPending()
}

/**
 * Result of processing a command through the agent engine.
 */
data class CommandResult(
    /** Tool call to execute (null if no tool was requested). */
    val toolCall: ToolCall?,
    /** Text to speak back to the user. */
    val speak: String? = null,
    /** Whether internet access is needed (for web tools). */
    val needsInternet: Boolean = false,
    /** Whether the command requires user confirmation before execution. */
    val requiresConfirmation: Boolean = false,
    /** Execution result if the tool was run immediately. */
    val result: ToolResult? = null,
    /** Whether the operation succeeded. */
    val success: Boolean = true,
) {
    companion object {
        fun failure(message: String) =
            CommandResult(
                toolCall = null,
                speak = message,
                success = false,
            )
    }
}
