package com.agenticos.agent.agent

import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.data.KgEmbedding
import com.agenticos.agent.data.KgEntity
import com.agenticos.agent.data.KnowledgeGraphDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Tool-level tests for [KnowledgeGraphService] covering the four query
 * modes with a mocked DAO (KG-001/KG-002 regression coverage).
 */
@ExperimentalCoroutinesApi
class KnowledgeGraphServiceTest {
    private lateinit var dao: KnowledgeGraphDao
    private lateinit var database: AgenticDatabase
    private lateinit var service: KnowledgeGraphService
    private lateinit var scriptedModel: EmbeddingModel

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        dao = mock()
        database = mock()
        whenever(database.knowledgeGraphDao()).thenReturn(dao)
        // Scripted model: two-term vocabulary so ranking is predictable
        scriptedModel =
            EmbeddingModel { text ->
                when {
                    text.contains("tokyo", ignoreCase = true) -> arrayOf(1f, 0f)
                    text.contains("finance", ignoreCase = true) -> arrayOf(0f, 1f)
                    else -> arrayOf(0.7071f, 0.7071f)
                }
            }
        service = KnowledgeGraphService(database, scriptedModel)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun entity(
        id: Long,
        name: String,
        type: String = "photo",
    ) = KgEntity(id = id, name = name, type = type)

    private fun embeddingFor(
        entityId: Long,
        vector: Array<Float>,
    ) = KgEmbedding(
        entityId = entityId,
        vector = VectorMath.serialize(vector),
        model = "scripted",
        dimension = vector.size,
    )

    @Test
    fun testMissingQueryReturnsError() =
        kotlinx.coroutines.test.runTest {
            val result = service.execute(mapOf("mode" to "entities"))
            assertFalse(result.success)
            assertEquals("Missing 'query' parameter", result.error)
        }

    @Test
    fun testUnknownModeReturnsError() =
        kotlinx.coroutines.test.runTest {
            val result = service.execute(mapOf("query" to "x", "mode" to "bogus"))
            assertFalse(result.success)
            assertEquals("Unknown mode: bogus", result.error)
        }

    @Test
    fun testEntitiesModeFiltersByName() =
        kotlinx.coroutines.test.runTest {
            whenever(dao.queryEntities(anyOrNull(), any())).doReturn(
                listOf(entity(1, "Tokyo trip photo"), entity(2, "Finance report"), entity(3, "tokyo skyline")),
            )
            val result = service.execute(mapOf("query" to "tokyo", "mode" to "entities"))
            assertTrue(result.success)
            assertTrue(result.summary!!.contains("2 entities"))
        }

    @Test
    fun testRelationsModeReturnsRelationsOfMatches() =
        kotlinx.coroutines.test.runTest {
            whenever(dao.queryEntities(anyOrNull(), any())).doReturn(
                listOf(entity(1, "Tokyo trip photo"), entity(2, "Finance report")),
            )
            whenever(dao.queryRelations(1L)).doReturn(emptyList())
            whenever(dao.queryRelations(2L)).doReturn(
                listOf(com.agenticos.agent.data.KgRelation(sourceEntityId = 2, targetEntityId = 3, type = "mentions")),
            )
            val result = service.execute(mapOf("query" to "report", "mode" to "relations"))
            assertTrue(result.success)
            assertTrue(result.summary!!.contains("1 relations"))
        }

    @Test
    fun testObservationsModeQueriesByPredicate() =
        kotlinx.coroutines.test.runTest {
            whenever(dao.queryObservationsByPredicate("met_at")).doReturn(
                listOf(com.agenticos.agent.data.KgObservation(entityId = 5, predicate = "met_at", objValue = "conference")),
            )
            val result = service.execute(mapOf("query" to "met_at", "mode" to "observations"))
            assertTrue(result.success)
            assertTrue(result.summary!!.contains("1 observations"))
        }

    @Test
    fun testSemanticModeUnavailableWithoutModel() =
        kotlinx.coroutines.test.runTest {
            val noModel = KnowledgeGraphService(database, embeddingModel = null)
            whenever(dao.queryEntities(anyOrNull(), any())).doReturn(emptyList())
            val result = noModel.execute(mapOf("query" to "tokyo", "mode" to "semantic"))
            assertTrue(result.success)
            assertTrue(result.summary!!.contains("unavailable"))
        }

    @Test
    fun testSemanticModeRanksBySimilarity() =
        kotlinx.coroutines.test.runTest {
            // Entity 1: tokyo-aligned vector; entity 2: finance-aligned; entity 3: no embedding stored
            val entities = listOf(entity(1, "Tokyo trip"), entity(2, "Finance report"), entity(3, "No embedding"))
            whenever(dao.queryEntities(anyOrNull(), any())).doReturn(entities)
            whenever(dao.getEmbedding(1L)).doReturn(embeddingFor(1, arrayOf(1f, 0f)))
            whenever(dao.getEmbedding(2L)).doReturn(embeddingFor(2, arrayOf(0f, 1f)))
            whenever(dao.getEmbedding(3L)).doReturn(null)

            val result = service.execute(mapOf("query" to "tokyo", "mode" to "semantic"))
            assertTrue(result.success)
            assertTrue(result.summary!!.contains("1 similar"))
            // The single hit must be the tokyo entity
            assertTrue(result.data.toString().contains("\"id\":1"))
        }

    @Test
    fun testSemanticModeBelowThresholdExcluded() =
        kotlinx.coroutines.test.runTest {
            whenever(dao.queryEntities(anyOrNull(), any())).doReturn(listOf(entity(2, "Finance report")))
            whenever(dao.getEmbedding(2L)).doReturn(embeddingFor(2, arrayOf(0f, 1f)))
            val result = service.execute(mapOf("query" to "tokyo", "mode" to "semantic"))
            assertTrue(result.success)
            assertTrue(result.summary!!.contains("0 similar"))
        }

    @Test
    fun testSemanticModeMalformedEmbeddingDegradesToZero() =
        kotlinx.coroutines.test.runTest {
            whenever(dao.queryEntities(anyOrNull(), any())).doReturn(listOf(entity(4, "Corrupt")))
            whenever(dao.getEmbedding(4L)).doReturn(KgEmbedding(entityId = 4, vector = "not,parseable", model = "x", dimension = 2))
            val result = service.execute(mapOf("query" to "tokyo", "mode" to "semantic"))
            assertTrue(result.success)
            assertTrue(result.summary!!.contains("0 similar"))
        }

    @Test
    fun testSemanticModeQueryAndStoredVectorUseSameSerialization() =
        kotlinx.coroutines.test.runTest {
            // Round-trip: whatever the model produces must survive serialize/parse
            val hashing = HashingEmbeddingModel()
            val embedded = hashing.embed("PDF Sarah sent last week")
            val stored = VectorMath.serialize(embedded)
            val reparsed = VectorMath.parse(stored)
            val selfSimilarity = VectorMath.cosineSimilarity(embedded, reparsed)
            assertEquals(1.0f, selfSimilarity, 1e-4f)
            assertNull(VectorMath.parse("corrupt,input,x"))
        }
}
