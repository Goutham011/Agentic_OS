package com.agenticos.agent.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Delete
import java.time.Instant

/**
 * Knowledge Graph - Entity
 *
 * Represents things, people, places, or concepts in the user's digital life.
 */
@Entity(
    tableName = "kg_entities",
    indices = [
        Index(value = ["type"], unique = false),
        Index(value = ["name"], unique = false),
    ],
)
data class KgEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val description: String? = null,
    val metadata: String? = null,
    val createdAt: Long = Instant.now().toEpochMilli(),
    val updatedAt: Long = Instant.now().toEpochMilli(),
)

/**
 * Knowledge Graph - Relation
 *
 * Represents relationships between entities (e.g., "knows", "located_at", "sent_to").
 */
@Entity(
    tableName = "kg_relations",
    indices = [
        Index(value = ["sourceEntityId", "targetEntityId"], unique = false),
    ],
)
data class KgRelation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceEntityId: Long,
    val targetEntityId: Long,
    val type: String,
    val weight: Float = 1.0f,
    val metadata: String? = null,
    val createdAt: Long = Instant.now().toEpochMilli(),
)

/**
 * Knowledge Graph - Observation
 *
 * Represents observations/facts about entities (e.g., "met_at_conference", "lives_in_tokyo").
 */
@Entity(tableName = "kg_observations")
data class KgObservation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityId: Long,
    val predicate: String,
    val objValue: String,
    val confidence: Float = 1.0f,
    val source: String? = null,
    val createdAt: Long = Instant.now().toEpochMilli(),
)

/**
 * Knowledge Graph - Embedding
 *
 * Stores vector embeddings for semantic search.
 */
@Entity(tableName = "kg_embeddings")
data class KgEmbedding(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityId: Long,
    val vector: String,
    val model: String,
    val dimension: Int,
    val createdAt: Long = Instant.now().toEpochMilli(),
)

/**
 * Knowledge Graph DAO
 */
@Dao
@Suppress("TooManyFunctions")
interface KnowledgeGraphDao {
    // Entities
    @Insert
    suspend fun insert(entity: KgEntity): Long

    @Query("SELECT * FROM kg_entities WHERE type = :type LIMIT :limit")
    suspend fun queryEntities(
        type: String?,
        limit: Int = 100,
    ): List<KgEntity>

    @Query("SELECT * FROM kg_entities WHERE name = :name LIMIT 1")
    suspend fun getEntityByName(name: String): KgEntity?

    @Query("SELECT * FROM kg_entities WHERE id = :id LIMIT 1")
    suspend fun getEntityById(id: Long): KgEntity?

    @Delete
    suspend fun delete(entity: KgEntity)

    // Relations
    @Insert
    suspend fun insert(relation: KgRelation): Long

    @Query("SELECT * FROM kg_relations WHERE sourceEntityId = :sourceId")
    suspend fun queryRelations(sourceId: Long): List<KgRelation>

    @Query("SELECT * FROM kg_relations WHERE targetEntityId = :targetId")
    suspend fun queryRelationsByTarget(targetId: Long): List<KgRelation>

    @Query("SELECT * FROM kg_relations WHERE sourceEntityId = :sourceId AND targetEntityId = :targetId AND type = :type LIMIT 1")
    suspend fun getRelationBetween(
        sourceId: Long,
        targetId: Long,
        type: String,
    ): KgRelation?

    // Observations
    @Insert
    suspend fun insert(observation: KgObservation): Long

    @Query("SELECT * FROM kg_observations WHERE entityId = :entityId")
    suspend fun queryObservations(entityId: Long): List<KgObservation>

    @Query("SELECT * FROM kg_observations WHERE predicate = :predicate")
    suspend fun queryObservationsByPredicate(predicate: String): List<KgObservation>

    // Embeddings
    @Insert
    suspend fun insert(embedding: KgEmbedding): Long

    @Query("SELECT * FROM kg_embeddings WHERE entityId = :entityId LIMIT 1")
    suspend fun getEmbedding(entityId: Long): KgEmbedding?
}
