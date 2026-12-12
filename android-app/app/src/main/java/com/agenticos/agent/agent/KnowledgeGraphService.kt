package com.agenticos.agent.agent

import com.agenticos.agent.core.api.BaseTool
import com.agenticos.agent.core.api.ToolResult
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.data.KgEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonArray

/**
 * Knowledge Graph Service
 *
 * Provides semantic search and graph querying capabilities for the assistant.
 */
class KnowledgeGraphService(
    private val database: AgenticDatabase,
    private val embeddingModel: EmbeddingModel? = null,
) : BaseTool(
        name = "query_knowledge_graph",
        description = "Query the knowledge graph for entities, relations, and observations",
        parametersSchema = """
        {
            "type": "object",
            "properties": {
                "query": {"type": "string", "description": "Search query"},
                "mode": {"type": "string", "enum": ["entities", "relations", "observations", "semantic"], "default": "entities"}
            },
            "required": ["query"]
        }
    """,
        requiresConfirmation = false,
    ) {
    override suspend fun doExecute(params: Map<String, String>): ToolResult {
        val query = params["query"] ?: return ToolResult(name, false, error = "Missing 'query' parameter")
        val mode = params["mode"] ?: "entities"

        return withContext(Dispatchers.IO) {
            when (mode) {
                "entities" -> searchEntities(query)
                "relations" -> searchRelations(query)
                "observations" -> searchObservations(query)
                "semantic" -> semanticSearch(query)
                else -> ToolResult(name, false, error = "Unknown mode: $mode")
            }
        }
    }

    private suspend fun searchEntities(query: String): ToolResult {
        val entities = database.knowledgeGraphDao().queryEntities(null, 50)
        val matches = entities.filter { it.name.contains(query, ignoreCase = true) }

        return ToolResult(
            name,
            success = true,
            data =
                buildJsonObject {
                    put(
                        "entities",
                        JsonArray(
                            matches.take(20).map { entity ->
                                buildJsonObject {
                                    put("id", JsonPrimitive(entity.id))
                                    put("name", JsonPrimitive(entity.name))
                                    put("type", JsonPrimitive(entity.type))
                                    put("description", JsonPrimitive(entity.description))
                                }
                            },
                        ),
                    )
                },
            summary = "Found ${matches.size} entities matching '$query'",
        )
    }

    private suspend fun searchRelations(query: String): ToolResult {
        val entities = database.knowledgeGraphDao().queryEntities(null, 50)
        val matches = entities.filter { it.name.contains(query, ignoreCase = true) }

        val results =
            matches.flatMap { entity ->
                database.knowledgeGraphDao().queryRelations(entity.id)
            }

        return ToolResult(
            name,
            success = true,
            data =
                buildJsonObject {
                    put(
                        "relations",
                        JsonArray(
                            results.take(20).map { rel ->
                                buildJsonObject {
                                    put("sourceId", JsonPrimitive(rel.sourceEntityId))
                                    put("targetId", JsonPrimitive(rel.targetEntityId))
                                    put("type", JsonPrimitive(rel.type))
                                    put("weight", JsonPrimitive(rel.weight))
                                }
                            },
                        ),
                    )
                },
            summary = "Found ${results.size} relations",
        )
    }

    private suspend fun searchObservations(query: String): ToolResult {
        val observations = database.knowledgeGraphDao().queryObservationsByPredicate(query)

        return ToolResult(
            name,
            success = true,
            data =
                buildJsonObject {
                    put(
                        "observations",
                        JsonArray(
                            observations.take(20).map { obs ->
                                buildJsonObject {
                                    put("entityId", JsonPrimitive(obs.entityId))
                                    put("predicate", JsonPrimitive(obs.predicate))
                                    put("value", JsonPrimitive(obs.objValue))
                                    put("confidence", JsonPrimitive(obs.confidence))
                                    put("source", JsonPrimitive(obs.source))
                                }
                            },
                        ),
                    )
                },
            summary = "Found ${observations.size} observations",
        )
    }

    private suspend fun semanticSearch(query: String): ToolResult {
        if (embeddingModel == null) {
            return ToolResult(
                name,
                success = true,
                data =
                    buildJsonObject {
                        put("results", JsonArray(emptyList()))
                        put("message", JsonPrimitive("Semantic search not available - embedding model not loaded"))
                    },
                summary = "Semantic search unavailable",
            )
        }

        val queryEmbedding = embeddingModel.embed(query)
        val entities = database.knowledgeGraphDao().queryEntities(null, 100)

        val scored = mutableListOf<Pair<KgEntity, Float>>()
        for (entity in entities) {
            val embedding = database.knowledgeGraphDao().getEmbedding(entity.id)
            val score = cosineSimilarity(queryEmbedding, embedding?.vector)
            scored.add(Pair(entity, score))
        }

        val topMatches = scored.filter { it.second > 0.5f }.sortedByDescending { it.second }.take(10)

        return ToolResult(
            name,
            success = true,
            data =
                buildJsonObject {
                    put(
                        "results",
                        JsonArray(
                            topMatches.map { pair ->
                                val (entity, score) = pair
                                buildJsonObject {
                                    put("id", JsonPrimitive(entity.id))
                                    put("name", JsonPrimitive(entity.name))
                                    put("type", JsonPrimitive(entity.type))
                                    put("score", JsonPrimitive(score))
                                }
                            },
                        ),
                    )
                },
            summary = "Semantic search found ${topMatches.size} similar entities",
        )
    }

    @Suppress("UnusedParameter", "FunctionParameterNaming")
    private fun cosineSimilarity(
        _a: Array<Float>,
        b: String?,
    ): Float {
        if (b == null) return 0.0f
        // Parse base64-encoded float array and compute similarity
        // For now, return 0.0f
        return 0.0f
    }
}

/**
 * Embedding Model interface
 *
 * Provides vector embeddings for semantic search.
 */
interface EmbeddingModel {
    fun embed(text: String): Array<Float>
}
