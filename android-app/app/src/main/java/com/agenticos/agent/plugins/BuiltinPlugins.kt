package com.agenticos.agent.plugins

import com.agenticos.agent.core.api.CapabilityPlugin
import com.agenticos.agent.core.api.PluginCapability

/**
 * Base class for plugins to reduce boilerplate.
 */
abstract class BasePlugin(
    override val id: String,
    override val name: String,
    override val version: String,
    override val capabilities: List<PluginCapability>,
) : CapabilityPlugin {
    override suspend fun initialize(): Boolean {
        return onInitialize()
    }

    override suspend fun shutdown() {
        onShutdown()
    }

    override fun isAvailable(): Boolean = true

    /** Override for custom initialization */
    protected open suspend fun onInitialize(): Boolean = true

    /** Override for custom cleanup */
    protected open fun onShutdown() {}
}

/**
 * Smart Home Plugin
 *
 * Provides device control, scene management, and automation for smart home.
 */
class SmartHomePlugin : BasePlugin(
    id = "smart_home",
    name = "Smart Home",
    version = "1.0.0",
    capabilities =
        listOf(
            PluginCapability.Tool(
                name = "smart_home_control",
                description = "Control smart home devices (lights, switches, thermostats, locks)",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "device_id": {"type": "string"},
                            "action": {"type": "string", "enum": ["turn_on", "turn_off", "set_brightness", "set_temperature", "lock", "unlock"]},
                            "value": {"type": "number"}
                        },
                        "required": ["device_id", "action"]
                    }
                    """.trimIndent(),
                requiresConfirmation = true,
                requiredPermissions = listOf("android.permission.INTERNET"),
            ),
            PluginCapability.Tool(
                name = "smart_home_query",
                description = "Query smart home device states",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "device_id": {"type": "string"},
                            "room": {"type": "string"}
                        }
                    }
                    """.trimIndent(),
                requiresConfirmation = false,
                requiredPermissions = listOf("android.permission.INTERNET"),
            ),
            PluginCapability.Tool(
                name = "smart_home_scene",
                description = "Activate or create smart home scenes",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "scene_id": {"type": "string"},
                            "action": {"type": "string", "enum": ["activate", "create", "delete"]},
                            "devices": {
                                "type": "array",
                                "items": {"type": "object"}
                            }
                        },
                        "required": ["scene_id", "action"]
                    }
                    """.trimIndent(),
                requiresConfirmation = true,
                requiredPermissions = listOf("android.permission.INTERNET"),
            ),
        ),
) {
    override suspend fun onInitialize(): Boolean {
        // Initialize Home Assistant / MQTT / Matter clients
        return true
    }
}

/**
 * Health Plugin
 *
 * Provides health tracking, fitness data, and wellness insights.
 */
class HealthPlugin : BasePlugin(
    id = "health",
    name = "Health & Fitness",
    version = "1.0.0",
    capabilities =
        listOf(
            PluginCapability.Tool(
                name = "health_log",
                description = "Log health data (weight, blood pressure, glucose, steps, sleep)",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "metric": {"type": "string", "enum": ["weight", "blood_pressure", "glucose", "steps", "sleep", "heart_rate", "water", "calories"]},
                            "value": {"type": "number"},
                            "unit": {"type": "string"},
                            "timestamp": {"type": "string", "format": "date-time"}
                        },
                        "required": ["metric", "value"]
                    }
                    """.trimIndent(),
                requiresConfirmation = false,
                requiredPermissions = listOf("android.permission.ACTIVITY_RECOGNITION"),
            ),
            PluginCapability.Tool(
                name = "health_query",
                description = "Query health trends and statistics",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "metric": {"type": "string"},
                            "period": {"type": "string", "enum": ["day", "week", "month", "year"]}
                        },
                        "required": ["metric"]
                    }
                    """.trimIndent(),
                requiresConfirmation = false,
                requiredPermissions = listOf("android.permission.ACTIVITY_RECOGNITION"),
            ),
            PluginCapability.Tool(
                name = "health_goal",
                description = "Set or check health goals",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "metric": {"type": "string"},
                            "target": {"type": "number"},
                            "period": {"type": "string", "enum": ["daily", "weekly", "monthly"]},
                            "action": {"type": "string", "enum": ["set", "get", "progress"]}
                        },
                        "required": ["metric", "action"]
                    }
                    """.trimIndent(),
                requiresConfirmation = false,
                requiredPermissions = listOf("android.permission.ACTIVITY_RECOGNITION"),
            ),
        ),
) {
    override suspend fun onInitialize(): Boolean {
        // Initialize Health Connect / Google Fit integration
        return true
    }
}

/**
 * Finance Plugin
 *
 * Provides expense tracking, budget management, and financial insights.
 */
class FinancePlugin : BasePlugin(
    id = "finance",
    name = "Personal Finance",
    version = "1.0.0",
    capabilities =
        listOf(
            PluginCapability.Tool(
                name = "finance_expense",
                description = "Log or query expenses",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "action": {"type": "string", "enum": ["add", "list", "total", "category"]},
                            "amount": {"type": "number"},
                            "category": {"type": "string"},
                            "description": {"type": "string"},
                            "date": {"type": "string", "format": "date"},
                            "account": {"type": "string"}
                        },
                        "required": ["action"]
                    }
                    """.trimIndent(),
                requiresConfirmation = true,
                requiredPermissions = emptyList(),
            ),
            PluginCapability.Tool(
                name = "finance_budget",
                description = "Manage budgets",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "action": {"type": "string", "enum": ["set", "get", "progress", "alert"]},
                            "category": {"type": "string"},
                            "amount": {"type": "number"},
                            "period": {"type": "string", "enum": ["weekly", "monthly", "yearly"]}
                        },
                        "required": ["action"]
                    }
                    """.trimIndent(),
                requiresConfirmation = false,
                requiredPermissions = emptyList(),
            ),
            PluginCapability.Tool(
                name = "finance_report",
                description = "Generate financial reports",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "type": {"type": "string", "enum": ["summary", "by_category", "by_account", "trends", "net_worth"]},
                            "period": {"type": "string", "enum": ["month", "quarter", "year", "custom"]},
                            "start_date": {"type": "string", "format": "date"},
                            "end_date": {"type": "string", "format": "date"}
                        },
                        "required": ["type"]
                    }
                    """.trimIndent(),
                requiresConfirmation = false,
                requiredPermissions = emptyList(),
            ),
        ),
) {
    override suspend fun onInitialize(): Boolean {
        // Initialize local database for finance data
        return true
    }
}
