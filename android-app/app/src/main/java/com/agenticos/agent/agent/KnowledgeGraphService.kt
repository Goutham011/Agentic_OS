package com.agenticos.agent.agent

import com.agenticos.agent.core.api.BaseTool
import com.agenticos.agent.core.api.ToolResult
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.data.KgEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.sqrt

/**
 * Vector math and serialization for the knowledge-graph embedding index.
 *
 * Wire format: comma-separated floats, e.g. "0.5,-0.25,1.0". Parsed vectors
 * are expected (but verified) to be L2-normalized; [cosineSimilarity]
 * normalizes defensively so a malformed or un-normalized vector degrades
 * to a smaller-but-valid score instead of returning garbage.
 */
internal object VectorMath {
    fun serialize(vector: Array<Float>): String = vector.joinToString(",")

    fun parse(serialized: String?): Array<Float>? {
        if (serialized.isNullOrBlank()) return null
        return try {
            Array(serialized.split(",").size) { i -> serialized.split(",")[i].trim().toFloat() }
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** Cosine similarity in [-1, 1]; 0f for null, blank, mismatched or all-zero vectors. */
    fun cosineSimilarity(
        a: Array<Float>,
        b: Array<Float>?,
    ): Float {
        if (b == null || a.size != b.size) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        if (normA == 0f || normB == 0f) return 0f
        return dot / (sqrt(normA) * sqrt(normB))
    }
}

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
        val model = embeddingModel
        if (model == null) {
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

        val queryEmbedding = model.embed(query)
        val entities = database.knowledgeGraphDao().queryEntities(null, 100)

        val scored = mutableListOf<Pair<KgEntity, Float>>()
        for (entity in entities) {
            val embedding = VectorMath.parse(database.knowledgeGraphDao().getEmbedding(entity.id)?.vector)
            val score = VectorMath.cosineSimilarity(queryEmbedding, embedding)
            scored.add(Pair(entity, score))
        }

        val topMatches = scored.filter { it.second > SIMILARITY_THRESHOLD }.sortedByDescending { it.second }.take(10)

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

    companion object {
        /** Minimum cosine similarity for a semantic-search hit. */
        const val SIMILARITY_THRESHOLD = 0.5f
    }
}

/**
 * Embedding Model interface
 *
 * Provides vector embeddings for semantic search.
 * Declared as a fun interface so scripted/test models can be lambdas.
 */
fun interface EmbeddingModel {
    fun embed(text: String): Array<Float>
}
