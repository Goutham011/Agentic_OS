package com.agenticos.agent.core.api

/**
 * Represents a capability that a plugin can provide.
 *
 * Plugins declare capabilities so the system can route requests
 * to the appropriate plugin.
 */
sealed interface PluginCapability {
    data class Tool(
        val name: String,
        val description: String,
        val parametersSchema: String,
        val requiresConfirmation: Boolean,
        val requiredPermissions: List<String>,
    ) : PluginCapability

    data class Intent(
        val action: String,
        val description: String,
    ) : PluginCapability

    data class Trigger(
        val name: String,
        val description: String,
    ) : PluginCapability
}

/**
 * Interface that all plugins must implement.
 *
 * Plugins are loaded dynamically as feature modules.
 * The core module defines this interface; implementations live in :app or feature modules.
 */
interface CapabilityPlugin {
    /** Unique identifier for this plugin (e.g., "smart_home", "health", "finance") */
    val id: String

    /** Human-readable name */
    val name: String

    /** Version of the plugin */
    val version: String

    /** Capabilities this plugin provides */
    val capabilities: List<PluginCapability>

    /** Initialize the plugin */
    suspend fun initialize(): Boolean

    /** Called when plugin should release resources */
    suspend fun shutdown()

    /** Check if plugin is available/healthy */
    fun isAvailable(): Boolean
}

/**
 * Plugin metadata for discovery and loading.
 */
@kotlinx.serialization.Serializable
data class PluginMetadata(
    val id: String,
    val name: String,
    val version: String,
    val moduleName: String,
    // Gradle module name for dynamic delivery
    val minApiLevel: Int = 24,
    val description: String = "",
    val iconRes: String? = null,
    val dependencies: List<String> = emptyList(),
)

/**
 * Plugin registry for managing loaded plugins.
 */
interface PluginRegistry {
    /** Register a plugin implementation */
    fun register(plugin: CapabilityPlugin)

    /** Unregister a plugin */
    fun unregister(pluginId: String)

    /** Get plugin by ID */
    fun get(pluginId: String): CapabilityPlugin?

    /** Get all registered plugins */
    fun getAll(): List<CapabilityPlugin>

    /** Get plugins providing a specific capability type */
    fun getByCapabilityType(typeName: String): List<CapabilityPlugin>

    /** Load a plugin dynamically from a feature module */
    suspend fun loadPlugin(metadata: PluginMetadata): CapabilityPlugin?

    /** Get available plugin metadata (from local catalog or remote) */
    suspend fun getAvailablePlugins(): List<PluginMetadata>
}
