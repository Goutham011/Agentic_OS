package com.agenticos.agent.agent

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for the feature-hashing embedding model and the vector math
 * backing knowledge-graph semantic search (KG-001/KG-002 remediation).
 */
class HashingEmbeddingModelTest {
    private val model = HashingEmbeddingModel()

    @Test
    fun testEmbeddingDimensionIsFixed() {
        val vector = model.embed("hello world")
        assertEquals(HashingEmbeddingModel.DEFAULT_DIMENSIONS, vector.size)
    }

    @Test
    fun testEmbeddingIsDeterministic() {
        val a = model.embed("photos from Tokyo trip")
        val b = model.embed("photos from Tokyo trip")
        assertArrayEquals(a, b)
    }

    @Test
    fun testEmbeddingIsL2Normalized() {
        val vector = model.embed("the quick brown fox")
        var normSquared = 0.0f
        for (v in vector) normSquared += v * v
        assertEquals(1.0f, kotlin.math.sqrt(normSquared), 1e-4f)
    }

    @Test
    fun testEmptyTextYieldsZeroVector() {
        val vector = model.embed("   ")
        assertTrue(vector.all { it == 0f })
    }

    @Test
    fun testSimilarTextsScoreHigherThanUnrelated() {
        val query = model.embed("photos from Tokyo trip")
        val similar = model.embed("Tokyo trip photos album")
        val unrelated = model.embed("quarterly finance spreadsheet report")

        val similarScore = VectorMath.cosineSimilarity(query, similar)
        val unrelatedScore = VectorMath.cosineSimilarity(query, unrelated)
        assertTrue(
            "similar=$similarScore should exceed unrelated=$unrelatedScore",
            similarScore > unrelatedScore,
        )
    }

    @Test
    fun testCustomDimensions() {
        val small = HashingEmbeddingModel(dimensions = 64)
        assertEquals(64, small.embed("test").size)
    }

    @Test
    fun testInvalidDimensionsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HashingEmbeddingModel(dimensions = 0)
        }
    }
}

class VectorMathTest {
    @Test
    fun testSerializeParseRoundTrip() {
        val original = arrayOf(0.5f, -0.25f, 1.0f, 0f)
        val parsed = VectorMath.parse(VectorMath.serialize(original))
        assertArrayEquals(original, parsed)
    }

    @Test
    fun testParseBlankReturnsNull() {
        assertEquals(null, VectorMath.parse(""))
        assertEquals(null, VectorMath.parse("   "))
    }

    @Test
    fun testParseMalformedReturnsNull() {
        assertEquals(null, VectorMath.parse("0.5,abc,1.0"))
    }

    @Test
    fun testCosineIdenticalVectorsIsOne() {
        val v = arrayOf(0.3f, 0.4f, 0.5f)
        assertEquals(1.0f, VectorMath.cosineSimilarity(v, arrayOf(0.3f, 0.4f, 0.5f)), 1e-5f)
    }

    @Test
    fun testCosineOrthogonalVectorsIsZero() {
        val a = arrayOf(1f, 0f)
        val b = arrayOf(0f, 1f)
        assertEquals(0f, VectorMath.cosineSimilarity(a, b), 1e-6f)
    }

    @Test
    fun testCosineOppositeVectorsIsMinusOne() {
        val a = arrayOf(1f, 0f)
        val b = arrayOf(-1f, 0f)
        assertEquals(-1.0f, VectorMath.cosineSimilarity(a, b), 1e-5f)
    }

    @Test
    fun testCosineNullVectorIsZero() {
        assertEquals(0f, VectorMath.cosineSimilarity(arrayOf(1f), null))
    }

    @Test
    fun testCosineDimensionMismatchIsZero() {
        assertEquals(0f, VectorMath.cosineSimilarity(arrayOf(1f, 0f), arrayOf(1f)))
    }

    @Test
    fun testCosineZeroVectorIsZero() {
        assertEquals(0f, VectorMath.cosineSimilarity(arrayOf(0f, 0f), arrayOf(1f, 1f)))
    }

    @Test
    fun testCosineUnnormalizedVectorsStillCorrect() {
        // Defensive normalization: (2,0) vs (3,0) must still be 1.0
        assertEquals(1.0f, VectorMath.cosineSimilarity(arrayOf(2f, 0f), arrayOf(3f, 0f)), 1e-5f)
    }
}
