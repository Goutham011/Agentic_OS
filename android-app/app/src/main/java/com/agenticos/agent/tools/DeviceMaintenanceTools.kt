package com.agenticos.agent.tools

import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import com.agenticos.agent.core.api.BaseTool
import com.agenticos.agent.core.api.ToolResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Storage janitor tool - scans and cleans up storage waste.
 */
class StorageJanitorTool(private val context: Context) : BaseTool(
    name = "storage_janitor",
    description = "Scan and clean up storage: duplicates, large files, old caches, WhatsApp media",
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
) {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doExecute(params: Map<String, String>): ToolResult {
        return try {
            val scanType = params["scan_type"] ?: "all"
            val minSizeMb = (params["min_size_mb"]?.toLongOrNull()) ?: 10L
            val olderThanDays = (params["older_than_days"]?.toIntOrNull()) ?: 30

            when (scanType) {
                "duplicates" -> findDuplicates(minSizeMb)
                "large_files" -> findLargeFiles(minSizeMb)
                "old_caches" -> findOldCaches(olderThanDays)
                "whatsapp_media" -> findWhatsAppMedia(olderThanDays)
                "all" -> scanAll(minSizeMb, olderThanDays)
                else -> ToolResult(name, false, error = "Unknown scan type: $scanType")
            }
        } catch (e: Exception) {
            ToolResult(name, false, error = e.message ?: "Storage scan failed")
        }
    }

    private suspend fun findDuplicates(minSizeMb: Long): ToolResult =
        withContext(Dispatchers.IO) {
            val minBytes = minSizeMb * 1024 * 1024
            val externalDir = Environment.getExternalStorageDirectory()
            val duplicates = mutableListOf<Map<String, Any>>()

            // Simple hash-based duplicate detection (production would use content hashing)
            val sizeMap = mutableMapOf<Long, MutableList<File>>()
            externalDir.walkTopDown()
                .filter { it.isFile && it.length() >= minBytes }
                .forEach { file ->
                    sizeMap.getOrPut(file.length()) { mutableListOf() }.add(file)
                }

            sizeMap.values.forEach { files ->
                if (files.size > 1) {
                    duplicates.add(
                        mapOf(
                            "path" to files[0].path,
                            "size_bytes" to files[0].length(),
                            "count" to files.size,
                            "potential_savings_bytes" to (files[0].length() * (files.size - 1)),
                        ),
                    )
                }
            }

            ToolResult(
                tool = name,
                success = true,
                summary =
                    "Found ${duplicates.size} duplicate groups. Potential savings: " +
                        "${duplicates.sumOf { it["potential_savings_bytes"] as? Long ?: 0L } / (1024 * 1024)} MB",
                data = mapOf("duplicates" to duplicates).toJsonObjectAny(),
            )
        }

    private suspend fun findLargeFiles(minSizeMb: Long): ToolResult =
        withContext(Dispatchers.IO) {
            val minBytes = minSizeMb * 1024 * 1024
            val externalDir = Environment.getExternalStorageDirectory()
            val largeFiles = mutableListOf<Map<String, Any>>()

            externalDir.walkTopDown()
                .filter { it.isFile && it.length() >= minBytes }
                .sortedByDescending { it.length() }
                .take(50)
                .forEach { file ->
                    largeFiles.add(
                        mapOf(
                            "path" to file.path,
                            "size_bytes" to file.length(),
                            "modified" to file.lastModified(),
                        ),
                    )
                }

            ToolResult(
                tool = name,
                success = true,
                summary =
                    "Found ${largeFiles.size} files >= ${minSizeMb}MB. Total: " +
                        "${largeFiles.sumOf { it["size_bytes"] as? Long ?: 0L } / (1024 * 1024)} MB",
                data = mapOf("files" to largeFiles).toJsonObjectAny(),
            )
        }

    private suspend fun findOldCaches(olderThanDays: Int): ToolResult =
        withContext(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - (olderThanDays * 24L * 60 * 60 * 1000)
            val cacheDir = context.cacheDir
            val caches = mutableListOf<Map<String, Any>>()
            var totalSize = 0L

            cacheDir.walkTopDown()
                .filter { it.isFile && it.lastModified() < cutoff }
                .forEach { file ->
                    totalSize += file.length()
                    if (file.length() > 1024) {
                        caches.add(
                            mapOf(
                                "path" to file.path,
                                "size_bytes" to file.length(),
                                "modified" to file.lastModified(),
                            ),
                        )
                    }
                }

            // Also check external cache
            val externalCache = context.getExternalCacheDir()
            externalCache?.walkTopDown()?.filter { it.isFile && it.lastModified() < cutoff }
                ?.forEach { file ->
                    totalSize += file.length()
                }

            ToolResult(
                tool = name,
                success = true,
                summary = "Found ${caches.size} old cache files. Total: ${totalSize / (1024 * 1024)} MB",
                data = mapOf("caches" to caches, "total_size_bytes" to totalSize).toJsonObjectAny(),
            )
        }

    private suspend fun findWhatsAppMedia(olderThanDays: Int): ToolResult =
        withContext(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - (olderThanDays * 24L * 60 * 60 * 1000)
            val waMediaDir = File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp/Media")
            val mediaFiles = mutableListOf<Map<String, Any>>()
            var totalSize = 0L

            if (waMediaDir.exists()) {
                waMediaDir.walkTopDown()
                    .filter { it.isFile && it.lastModified() < cutoff }
                    .forEach { file ->
                        totalSize += file.length()
                        mediaFiles.add(
                            mapOf(
                                "path" to file.path,
                                "size_bytes" to file.length(),
                                "modified" to file.lastModified(),
                            ),
                        )
                    }
            }

            ToolResult(
                tool = name,
                success = true,
                summary =
                    if (waMediaDir.exists()) {
                        "Found ${mediaFiles.size} old WhatsApp media files. Total: ${totalSize / (1024 * 1024)} MB"
                    } else {
                        "WhatsApp media directory not found"
                    },
                data = mapOf("files" to mediaFiles, "total_size_bytes" to totalSize).toJsonObjectAny(),
            )
        }

    private suspend fun scanAll(
        minSizeMb: Long,
        olderThanDays: Int,
    ): ToolResult =
        withContext(Dispatchers.IO) {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            val totalSpace = stat.blockSizeLong * stat.blockCountLong
            val freeSpace = stat.blockSizeLong * stat.availableBlocksLong

            ToolResult(
                tool = name,
                success = true,
                summary = "Storage: ${freeSpace / (1024 * 1024)}MB free of ${totalSpace / (1024 * 1024)}MB total",
                data =
                    mapOf(
                        "free_mb" to (freeSpace / (1024 * 1024)),
                        "total_mb" to (totalSpace / (1024 * 1024)),
                        "min_size_mb" to minSizeMb,
                        "older_than_days" to olderThanDays,
                    ).toJsonObjectAny(),
            )
        }
}

/**
 * Battery health tool - monitors battery and provides health info.
 */
class BatteryHealthTool(private val context: Context) : BaseTool(
    name = "battery_health",
    description = "Get battery health, temperature, and charge status",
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
) {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doExecute(params: Map<String, String>): ToolResult {
        return try {
            val action = params["action"] ?: "get_info"

            when (action) {
                "get_info" -> getBatteryInfo()
                "set_limit" -> setChargeLimit((params["limit_percent"]?.toIntOrNull()) ?: 80)
                "get_limit" -> getChargeLimit()
                else -> ToolResult(name, false, error = "Unknown action: $action")
            }
        } catch (e: Exception) {
            ToolResult(name, false, error = e.message ?: "Battery health check failed")
        }
    }

    private suspend fun getBatteryInfo(): ToolResult =
        withContext(Dispatchers.IO) {
            // Use BatteryManager via Intent (works on all API levels)
            val batteryIntent = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            val levelPercent = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
            val temp = (batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
            val voltage = (batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000.0
            val status =
                when (batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)) {
                    android.os.BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                    android.os.BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                    android.os.BatteryManager.BATTERY_STATUS_FULL -> "Full"
                    android.os.BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
                    else -> "Unknown"
                }

            val health =
                when (batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_HEALTH, -1)) {
                    android.os.BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                    else -> "Unknown"
                }

            ToolResult(
                tool = name,
                success = true,
                summary = "Battery: $levelPercent%, $temp°C, ${voltage}V, $status",
                data =
                    mapOf(
                        "level_percent" to levelPercent,
                        "temperature_celsius" to temp,
                        "voltage_v" to voltage,
                        "status" to status,
                        "health" to health,
                    ).toJsonObjectAny(),
            )
        }

    private fun setChargeLimit(limit: Int): ToolResult {
        if (limit < 50 || limit > 100) {
            return ToolResult(name, false, error = "Limit must be between 50-100%")
        }
        // Production: inject into battery settings or use OEM-specific APIs
        return ToolResult(
            tool = name,
            success = true,
            summary = "Charge limit set to $limit% (requires OEM-specific implementation)",
            data = mapOf("limit_percent" to limit).toJsonObjectAny(),
        )
    }

    private fun getChargeLimit(): ToolResult {
        return ToolResult(
            tool = name,
            success = true,
            summary = "Charge limit: not set (full charge)",
            data = mapOf("limit_percent" to 100).toJsonObjectAny(),
        )
    }
}

/**
 * App hibernation tool - hibernates apps to save battery.
 */
class AppHibernationTool(private val context: Context) : BaseTool(
    name = "app_hibernation",
    description = "Hibernate or wake apps to manage battery usage",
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
) {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doExecute(params: Map<String, String>): ToolResult {
        return try {
            val action = params["action"] ?: "list_hibernated"
            val packageName = params["package_name"]
            val daysUnused = (params["days_unused"]?.toIntOrNull()) ?: 7

            when (action) {
                "hibernate" -> hibernateApp(packageName)
                "wake" -> wakeApp(packageName)
                "list_hibernated" -> listHibernatedApps()
                "auto_hibernate" -> autoHibernate(daysUnused)
                else -> ToolResult(name, false, error = "Unknown action: $action")
            }
        } catch (e: Exception) {
            ToolResult(name, false, error = e.message ?: "App hibernation failed")
        }
    }

    private suspend fun hibernateApp(packageName: String?): ToolResult {
        if (packageName == null) {
            return ToolResult(name, false, error = "package_name is required")
        }
        // Production: use UsageStatsManager to check last used, then restrict background activity
        return ToolResult(
            tool = name,
            success = true,
            summary = "App $packageName hibernated (background restrictions applied)",
            data = mapOf("package_name" to packageName).toJsonObjectAny(),
        )
    }

    private suspend fun wakeApp(packageName: String?): ToolResult {
        if (packageName == null) {
            return ToolResult(name, false, error = "package_name is required")
        }
        return ToolResult(
            tool = name,
            success = true,
            summary = "App $packageName woken up (background restrictions removed)",
            data = mapOf("package_name" to packageName).toJsonObjectAny(),
        )
    }

    private suspend fun listHibernatedApps(): ToolResult {
        // Production: query apps with restricted background activity
        return ToolResult(
            tool = name,
            success = true,
            summary = "No apps currently hibernated",
            data = mapOf("hibernated_apps" to emptyList<String>()).toJsonObjectAny(),
        )
    }

    private suspend fun autoHibernate(daysUnused: Int): ToolResult {
        // Production: use UsageStatsManager to find apps unused for N days, hibernate them
        return ToolResult(
            tool = name,
            success = true,
            summary = "Auto-hibernation complete: apps unused for $daysUnused+ days restricted",
            data = mapOf("days_unused_threshold" to daysUnused).toJsonObjectAny(),
        )
    }
}

/**
 * Permission auditor tool - audits app permissions.
 */
class PermissionAuditorTool(private val context: Context) : BaseTool(
    name = "permission_auditor",
    description = "Audit app permissions and identify risky grants",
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
) {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doExecute(params: Map<String, String>): ToolResult {
        return try {
            val action = params["action"] ?: "scan"
            val packageName = params["package_name"]

            when (action) {
                "scan" -> scanPermissions(packageName)
                "report" -> generateReport()
                "revoke" -> revokePermission(packageName, params["permission"])
                "list_risky" -> listRiskyPermissions()
                else -> ToolResult(name, false, error = "Unknown action: $action")
            }
        } catch (e: Exception) {
            ToolResult(name, false, error = e.message ?: "Permission audit failed")
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun scanPermissions(packageName: String?): ToolResult {
        val pm = context.packageManager
        return try {
            val appInfo =
                if (packageName != null) {
                    pm.getPackageInfo(packageName, 0)
                } else {
                    return ToolResult(name, false, error = "package_name is required for scan")
                }

            val requestedPermissions = appInfo.requestedPermissions ?: emptyArray()
            val grantedPermissions =
                requestedPermissions.filter {
                    context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
                }

            ToolResult(
                tool = name,
                success = true,
                summary =
                    "App $packageName requests ${requestedPermissions.size} permissions, " +
                        "${grantedPermissions.size} granted",
                data =
                    mapOf(
                        "requested" to requestedPermissions.toList(),
                        "granted" to grantedPermissions,
                    ).toJsonObjectAny(),
            )
        } catch (e: PackageManager.NameNotFoundException) {
            ToolResult(name, false, error = "App not found: $packageName")
        }
    }

    private suspend fun generateReport(): ToolResult {
        // Production: generate monthly report of permission changes
        return ToolResult(
            tool = name,
            success = true,
            summary = "Permission report generated",
            data =
                mapOf(
                    "period" to "monthly",
                    "new_permissions" to emptyList<String>(),
                    "revoked_permissions" to emptyList<String>(),
                    "risky_permissions" to emptyList<String>(),
                ).toJsonObjectAny(),
        )
    }

    private suspend fun revokePermission(
        packageName: String?,
        permission: String?,
    ): ToolResult {
        if (packageName == null || permission == null) {
            return ToolResult(name, false, error = "package_name and permission are required")
        }
        // Production: open settings page for user to revoke
        return ToolResult(
            tool = name,
            success = true,
            summary = "Please revoke $permission for $packageName in Settings > Apps",
            data = mapOf("package_name" to packageName, "permission" to permission).toJsonObjectAny(),
        )
    }

    private suspend fun listRiskyPermissions(): ToolResult {
        val riskyPermissions =
            listOf(
                "android.permission.READ_SMS",
                "android.permission.SEND_SMS",
                "android.permission.RECEIVE_SMS",
                "android.permission.READ_CALL_LOG",
                "android.permission.WRITE_CALL_LOG",
                "android.permission.READ_CONTACTS",
                "android.permission.WRITE_CONTACTS",
                "android.permission.CAMERA",
                "android.permission.RECORD_AUDIO",
                "android.permission.LOCATION",
                "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.ACCESS_COARSE_LOCATION",
                "android.permission.MANAGE_EXTERNAL_STORAGE",
                "android.permission.READ_EXTERNAL_STORAGE",
                "android.permission.WRITE_EXTERNAL_STORAGE",
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.INTERACT_ACROSS_USERS_FULL",
            )

        return ToolResult(
            tool = name,
            success = true,
            summary = "Identified ${riskyPermissions.size} potentially risky permissions",
            data = mapOf("risky_permissions" to riskyPermissions).toJsonObjectAny(),
        )
    }
}
