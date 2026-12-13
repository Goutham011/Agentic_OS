package com.agenticos.agent.agent

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Deterministic feature-hashing embedding model (the "hashing trick").
 *
 * Produces a fixed-dimension, L2-normalized vector from text without any
 * downloadable model, giving semantic search an on-device baseline. Token
 * and character n-grams are hashed into buckets with sublinear term
 * weighting, so texts sharing vocabulary land close together.
 *
 * Swap-in path for Plan.md's ONNX index: any [EmbeddingModel] returning
 * L2-normalized vectors is interchangeable at the DI site.
 */
class HashingEmbeddingModel(
    private val dimensions: Int = DEFAULT_DIMENSIONS,
) : EmbeddingModel {
    init {
        require(dimensions > 0) { "dimensions must be positive" }
    }

    override fun embed(text: String): Array<Float> {
        val vector = FloatArray(dimensions)
        val tokens = tokenize(text)
        if (tokens.isEmpty()) return vector.toTypedArray()

        // Term-frequency weights with sublinear scaling
        val termCounts = HashMap<String, Int>()
        tokens.forEach { term -> termCounts[term] = (termCounts[term] ?: 0) + 1 }

        for ((term, count) in termCounts) {
            val weight = (1.0 + ln(count.toDouble())).toFloat()
            // Hash the term itself and its character trigrams into buckets,
            // with a deterministic +/- sign so hash collisions partially cancel
            for (feature in featuresOf(term)) {
                val bucket = feature.mod(dimensions)
                val sign = if (feature.mod(2) == 0) 1.0f else -1.0f
                vector[bucket] += sign * weight
            }
        }

        // L2-normalize so cosine similarity reduces to a dot product
        var normSquared = 0.0f
        for (v in vector) normSquared += v * v
        val norm = sqrt(normSquared)
        if (norm > 0f) {
            for (i in vector.indices) vector[i] /= norm
        }
        return vector.toTypedArray()
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }

    private fun featuresOf(term: String): List<Int> {
        val features = mutableListOf(term.hashCode())
        if (term.length >= TRIGRAM_MIN_LENGTH) {
            for (i in 0..term.length - TRIGRAM_MIN_LENGTH) {
                features.add(term.substring(i, i + TRIGRAM_MIN_LENGTH).hashCode())
            }
        }
        return features
    }

    companion object {
        const val DEFAULT_DIMENSIONS = 256
        private const val TRIGRAM_MIN_LENGTH = 3
    }
}
