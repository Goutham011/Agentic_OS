package com.agenticos.agent.core.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Structured response from an LLM inference.
 *
 * Part of the core API, extracted from models.Models for clean separation.
 */
@Serializable
data class LLMResponse(
    val tool: String? = null,
    val params: JsonObject? = null,
    val speak: String? = null,
    val needsInternet: Boolean = false,
)
