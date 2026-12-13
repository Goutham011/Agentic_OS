package com.agenticos.agent.plugins

import com.agenticos.agent.core.api.PluginCapability

/**
 * Device Maintenance Plugin
 *
 * Provides storage cleanup, battery health monitoring, app hibernation,
 * and permission auditing capabilities.
 */
class DeviceMaintenancePlugin : BasePlugin(
    id = "device_maintenance",
    name = "Device Maintenance Suite",
    version = "1.0.0",
    capabilities =
        listOf(
            PluginCapability.Tool(
                name = "storage_scan",
                description = "Scan storage for duplicates, large files, old caches, WhatsApp sent media",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "scan_type": {"type": "string", "enum": ["duplicates", "large_files", "old_caches", "whatsapp_media", "all"]},
                            "min_size_mb": {"type": "number", "minimum": 1},
                            "older_than_days": {"type": "number", "minimum": 1}
                        }
                    }
                    """.trimIndent(),
                requiresConfirmation = false,
                requiredPermissions = listOf("android.permission.MANAGE_EXTERNAL_STORAGE"),
            ),
            PluginCapability.Tool(
                name = "storage_clean",
                description = "Clean up identified storage waste",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "items": {"type": "array", "items": {"type": "object"}},
                            "dry_run": {"type": "boolean", "default": true}
                        },
                        "required": ["items"]
                    }
                    """.trimIndent(),
                requiresConfirmation = true,
                requiredPermissions = listOf("android.permission.MANAGE_EXTERNAL_STORAGE"),
            ),
            PluginCapability.Tool(
                name = "battery_health",
                description = "Get battery health info and set charge limit",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "action": {"type": "string", "enum": ["get_info", "set_limit", "get_limit"]},
                            "limit_percent": {"type": "integer", "minimum": 50, "maximum": 100}
                        },
                        "required": ["action"]
                    }
                    """.trimIndent(),
                requiresConfirmation = true,
                requiredPermissions = listOf("android.permission.WRITE_SECURE_SETTINGS"),
            ),
            PluginCapability.Tool(
                name = "app_hibernate",
                description = "Hibernate or wake up apps to save battery",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "action": {"type": "string", "enum": ["hibernate", "wake", "list_hibernated", "auto_hibernate"]},
                            "package_name": {"type": "string"},
                            "days_unused": {"type": "integer", "minimum": 1}
                        },
                        "required": ["action"]
                    }
                    """.trimIndent(),
                requiresConfirmation = true,
                requiredPermissions = listOf("android.permission.QUERY_ALL_PACKAGES", "android.permission.REORDER_TASKS"),
            ),
            PluginCapability.Tool(
                name = "permission_audit",
                description = "Audit app permissions and generate monthly report",
                parametersSchema =
                    """
                    {
                        "type": "object",
                        "properties": {
                            "action": {"type": "string", "enum": ["scan", "report", "revoke", "list_risky"]},
                            "package_name": {"type": "string"},
                            "permission": {"type": "string"}
                        }
                    }
                    """.trimIndent(),
                requiresConfirmation = true,
                requiredPermissions = listOf("android.permission.QUERY_ALL_PACKAGES"),
            ),
        ),
) {
    override suspend fun onInitialize(): Boolean {
        // Initialize maintenance services
        return true
    }
}
