package com.agenticos.agent

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.kg.Entity
import com.agenticos.agent.kg.EntityType
import com.agenticos.agent.kg.Relation
import com.agenticos.agent.kg.RelationType
import com.agenticos.agent.kg.Observation
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KnowledgeGraphTest {
    
    private lateinit var context: Context
    private lateinit var database: AgenticDatabase
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AgenticDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }
    
    @After
    fun teardown() {
        database.close()
    }
    
    @Test
    fun `entity creation persists correctly`() = runBlocking {
        val entity = Entity(
            id = "person_1",
            type = EntityType.PERSON,
            name = "John Doe",
            description = "Software engineer"
        )
        
        database.entityDao().insert(entity)
        val loaded = database.entityDao().getById("person_1")
        
        assertNotNull(loaded)
        assertEquals("person_1", loaded?.id)
        assertEquals(EntityType.PERSON, loaded?.type)
        assertEquals("John Doe", loaded?.name)
    }
    
    @Test
    fun `relation connects entities correctly`() = runBlocking {
        val relation = Relation(
            id = "rel_1",
            sourceEntityId = "person_1",
            targetEntityId = "company_1",
            type = RelationType.WORKS_AT,
            description = "Employed at"
        )
        
        database.relationDao().insert(relation)
        val loaded = database.relationDao().getById("rel_1")
        
        assertNotNull(loaded)
        assertEquals("person_1", loaded?.sourceEntityId)
        assertEquals("company_1", loaded?.targetEntityId)
        assertEquals(RelationType.WORKS_AT, loaded?.type)
    }
    
    @Test
    fun `observation attached to entity`() = runBlocking {
        val observation = Observation(
            id = "obs_1",
            entityId = "person_1",
            content = "Likes coffee"
        )
        
        database.observationDao().insert(observation)
        val loaded = database.observationDao().getById("obs_1")
        
        assertNotNull(loaded)
        assertEquals("person_1", loaded?.entityId)
        assertEquals("Likes coffee", loaded?.content)
    }
    
    @Test
    fun `entity type enum contains all types`() = runBlocking {
        val types = EntityType.values()
        
        assertTrue(types.contains(EntityType.PERSON))
        assertTrue(types.contains(EntityType.LOCATION))
        assertTrue(types.contains(EntityType.EVENT))
        assertTrue(types.contains(EntityType.CONCEPT))
        assertTrue(types.contains(EntityType.DOCUMENT))
        assertTrue(types.contains(EntityType.APP))
    }
    
    @Test
    fun `relation type enum contains all types`() = runBlocking {
        val types = RelationType.values()
        
        assertTrue(types.contains(RelationType.KNOWS))
        assertTrue(types.contains(RelationType.WORKS_AT))
        assertTrue(types.contains(RelationType.LOCATED_IN))
        assertTrue(types.contains(RelationType.ASSOCIATED_WITH))
        assertTrue(types.contains(RelationType.CONTAINS))
        assertTrue(types.contains(RelationType.RELATED_TO))
    }
    
    @Test
    fun `entity search by type works`() = runBlocking {
        database.entityDao().insertAll(listOf(
            Entity("person_1", EntityType.PERSON, "Alice"),
            Entity("person_2", EntityType.PERSON, "Bob"),
            Entity("loc_1", EntityType.LOCATION, "Paris")
        ))
        
        val people = database.entityDao().getByType(EntityType.PERSON)
        
        assertEquals(2, people.size)
        assertTrue(people.all { it.type == EntityType.PERSON })
    }
}
