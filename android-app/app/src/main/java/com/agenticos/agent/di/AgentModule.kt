package com.agenticos.agent.di

import android.content.Context
import com.agenticos.agent.agent.KnowledgeGraphService
import com.agenticos.agent.agent.RuleBasedAgentEngine
import com.agenticos.agent.automation.AutomationEngine
import com.agenticos.agent.core.api.AgentEngine
import com.agenticos.agent.core.api.LLMManager
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.llm.RuleBasedLLMManager
import com.agenticos.agent.tools.ToolRegistry
import com.agenticos.agent.voice.VoiceManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt DI module providing application-level dependencies.
 *
 * ARC-2: Consolidates dependency creation into a single module,
 * replacing the manual instantiation in AgentForegroundService.
 *
 * - [LLMManager]: Currently [RuleBasedLLMManager] (prototype);
 *   swap for [MediaPipeLLMManager] when MediaPipe tasks are ready.
 * - [ToolRegistry]: Aggregates all tool implementations and enforces
 *   permission checks before execution.
 * - [VoiceManager]: Porcupine wake word + Google Cloud Speech recognition.
 * - [AutomationEngine]: Evaluates and executes automation rules.
 * - [AgenticDatabase]: SQLCipher-encrypted Room database with Knowledge Graph.
 * - [KnowledgeGraphService]: Semantic search and graph querying tool.
 */
@Module
@InstallIn(SingletonComponent::class)
object AgentModule {
    @Provides
    @Singleton
    fun provideLlmManager(): LLMManager = RuleBasedLLMManager()

    @Provides
    @Singleton
    fun provideAgenticDatabase(
        @ApplicationContext context: Context,
    ): AgenticDatabase = AgenticDatabase.getInstance(context)

    @Provides
    @Singleton
    fun provideKnowledgeGraphService(database: AgenticDatabase): KnowledgeGraphService = KnowledgeGraphService(database)

    @Provides
    @Singleton
    fun provideToolRegistry(
        @ApplicationContext context: Context,
        knowledgeGraphService: KnowledgeGraphService,
    ): ToolRegistry = ToolRegistry(context, knowledgeGraphService)

    @Provides
    @Singleton
    fun provideAutomationEngine(
        @ApplicationContext context: Context,
        toolRegistry: ToolRegistry,
    ): AutomationEngine = AutomationEngine(context, toolRegistry)

    @Provides
    @Singleton
    fun provideVoiceManager(
        @ApplicationContext context: Context,
    ): VoiceManager = VoiceManager(context)

    @Provides
    @Singleton
    fun provideAgentEngine(
        llmManager: LLMManager,
        toolRegistry: ToolRegistry,
    ): AgentEngine = RuleBasedAgentEngine(llmManager, toolRegistry)
}
