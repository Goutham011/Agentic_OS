package com.agenticos.agent.core.api

/**
 * Language Model (LLM) manager for inference.
 *
 * Two strategies are available:
 * - RuleBasedLLMManager in :app — pattern matching on known commands
 * - MediaPipeLLMManager (future) — on-device models via MediaPipe Tasks
 *
 * Implementations are provided via Hilt DI.
 */
interface LLMManager {
    /**
     * @param userText The user's voice/text input
     * @param context Map containing device context (screen, notifications, etc.)
     * @return Structured response with optional tool call
     */
    suspend fun inferWithContext(
        userText: String,
        context: Map<String, Any>,
    ): LLMResponse

    /**
     * Convenience method: infer without explicit context.
     */
    suspend fun infer(userText: String): LLMResponse = inferWithContext(userText, emptyMap())

    /**
     * Human-readable description of the active inference backend.
     */
    fun getModelInfo(): String
}
