package com.agenticos.agent.di

import android.content.Context
import com.agenticos.agent.agent.EmbeddingModel
import com.agenticos.agent.agent.HashingEmbeddingModel
import com.agenticos.agent.agent.KnowledgeGraphService
import com.agenticos.agent.agent.RuleBasedAgentEngine
import com.agenticos.agent.automation.AutomationEngine
import com.agenticos.agent.companion.PhoneCompanionGateway
import com.agenticos.agent.core.api.AgentEngine
import com.agenticos.agent.core.api.LLMManager
import com.agenticos.agent.core.companion.CompanionGateway
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.llm.RuleBasedLLMManager
import com.agenticos.agent.plugins.DefaultPluginRegistry
import com.agenticos.agent.plugins.SmartHomePlugin
import com.agenticos.agent.plugins.HealthPlugin
import com.agenticos.agent.plugins.FinancePlugin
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
 * - [PluginRegistry]: Manages dynamic feature modules (Smart Home, Health, Finance).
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
    ): AgenticDatabase = createDatabaseWithFallback(context)

    @Provides
    @Singleton
    fun provideEmbeddingModel(): EmbeddingModel = HashingEmbeddingModel()

    @Provides
    @Singleton
    fun provideKnowledgeGraphService(
        database: AgenticDatabase,
        embeddingModel: EmbeddingModel,
    ): KnowledgeGraphService = KnowledgeGraphService(database, embeddingModel)

    @Provides
    @Singleton
    fun provideToolRegistry(
        @ApplicationContext context: Context,
        knowledgeGraphService: KnowledgeGraphService,
    ): ToolRegistry = ToolRegistry(context, knowledgeGraphService)

    @Provides
    @Singleton
    fun providePluginRegistry(
        @ApplicationContext context: Context,
    ): DefaultPluginRegistry =
        DefaultPluginRegistry(context).also { registry ->
            // Register built-in plugins
            registry.register(SmartHomePlugin())
            registry.register(HealthPlugin())
            registry.register(FinancePlugin())
        }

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

    @Provides
    @Singleton
    fun provideCompanionGateway(
        @ApplicationContext context: Context,
        agentEngine: AgentEngine,
    ): CompanionGateway = PhoneCompanionGateway(context, agentEngine)

    /**
     * Provides the database with automatic fallback to in-memory if encrypted DB fails.
     * All corruption recovery is handled inside AgenticDatabase.getInstance().
     */
    private fun createDatabaseWithFallback(context: Context): AgenticDatabase {
        return AgenticDatabase.getInstance(context)
    }
}
