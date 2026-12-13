package com.agenticos.agent.plugins

import android.content.Context
import android.content.pm.PackageManager
import com.agenticos.agent.core.api.CapabilityPlugin
import com.agenticos.agent.core.api.PluginMetadata
import com.agenticos.agent.core.api.PluginRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Default implementation of PluginRegistry.
 *
 * Manages plugin lifecycle and provides capability-based lookup.
 */
class DefaultPluginRegistry(
    private val context: Context,
) : PluginRegistry {
    private val plugins = mutableMapOf<String, CapabilityPlugin>()
    private val pluginMetadata = mutableMapOf<String, PluginMetadata>()

    init {
        // Register built-in plugins
        registerBuiltinPlugins()
    }

    override fun register(plugin: CapabilityPlugin) {
        plugins[plugin.id] = plugin
    }

    override fun unregister(pluginId: String) {
        plugins.remove(pluginId)
    }

    override fun get(pluginId: String): CapabilityPlugin? = plugins[pluginId]

    override fun getAll(): List<CapabilityPlugin> = plugins.values.toList()

    override fun getByCapabilityType(typeName: String): List<CapabilityPlugin> {
        return plugins.values.filter { plugin ->
            plugin.capabilities.any { it.javaClass.simpleName == typeName }
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun loadPlugin(metadata: PluginMetadata): CapabilityPlugin? {
        // For dynamic feature modules, we use SplitCompat / Play Core
        // This is a stub - real implementation would use Play Feature Delivery
        return withContext(Dispatchers.IO) {
            try {
                // Check if module is already installed
                val pm = context.packageManager
                val modulePackage = "${context.packageName}.${metadata.moduleName}"

                try {
                    pm.getPackageInfo(modulePackage, 0)
                    // Module already installed, load via reflection
                    loadPluginClass(modulePackage, metadata)
                } catch (e: PackageManager.NameNotFoundException) {
                    // Module not installed - would trigger download via Play Core
                    null
                }
            } catch (e: Exception) {
                android.util.Log.e("PluginRegistry", "Failed to load plugin ${metadata.id}", e)
                null
            }
        }
    }

    override suspend fun getAvailablePlugins(): List<PluginMetadata> {
        return withContext(Dispatchers.IO) {
            // Return cached metadata + any remote catalog
            pluginMetadata.values.toList()
        }
    }

    private fun registerBuiltinPlugins() {
        // Register core plugins that ship with base APK
        val corePlugins =
            listOf(
                PluginMetadata(
                    id = "core_tools",
                    name = "Core Tools",
                    version = "1.0.0",
                    moduleName = "app",
                    // Built into base APK
                    minApiLevel = 24,
                    description = "Built-in tools: SMS, calls, alarms, media, settings",
                ),
                PluginMetadata(
                    id = "knowledge_graph",
                    name = "Knowledge Graph",
                    version = "1.0.0",
                    moduleName = "app",
                    minApiLevel = 24,
                    description = "Entity/relation/observation graph with semantic search",
                ),
                PluginMetadata(
                    id = "automation",
                    name = "Automation Engine",
                    version = "1.0.0",
                    moduleName = "app",
                    minApiLevel = 24,
                    description = "Trigger/condition/action automation rules",
                ),
                PluginMetadata(
                    id = "device_maintenance",
                    name = "Device Maintenance Suite",
                    version = "1.0.0",
                    moduleName = "app",
                    minApiLevel = 24,
                    description = "Storage janitor, battery health, app hibernation, permission auditor",
                ),
            )

        corePlugins.forEach { pluginMetadata[it.id] = it }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun loadPluginClass(
        modulePackage: String,
        metadata: PluginMetadata,
    ): CapabilityPlugin? {
        // Use reflection to load plugin implementation class
        // Class name convention: {moduleName}.plugins.{PluginId}Plugin
        val className = "$modulePackage.plugins.${capitalize(metadata.id)}Plugin"
        return try {
            val clazz = Class.forName(className)
            val instance = clazz.getDeclaredConstructor().newInstance() as CapabilityPlugin
            register(instance)
            instance
        } catch (e: Exception) {
            android.util.Log.w("PluginRegistry", "Could not load plugin class $className", e)
            null
        }
    }

    private fun capitalize(str: String): String =
        str.replace(Regex("_(.)")) { it.groupValues[1].uppercase() }
            .replaceFirstChar { it.uppercase() }
}
