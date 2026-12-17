package com.agenticos.agent.automation

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.flow.first

class AutomationCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    companion object {
        private const val TAG = "AutomationCheckWorker"
    }

    private val database: AgenticDatabase
        get() = getDatabaseWithFallback(applicationContext)

    override suspend fun doWork(): Result {
        return try {
            val rules = database.automationRuleDao().getEnabledRules().first()
            Log.d(TAG, "Checking ${rules.size} automation rules")

            // Check TIME-based automations with cron expressions

            for (rule in rules) {
                when (rule.triggerType) {
                    "TIME" -> {
                        val cronExpr = rule.cronExpression
                        if (cronExpr != null &&
                            CronParser.matchesInWindow(cronExpr, AutomationEngine.CHECK_INTERVAL_MINUTES)
                        ) {
                            Log.d(TAG, "Cron matched in window for rule: ${rule.name}")
                            triggerTimeRule(rule)
                        }
                    }
                }
            }

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking automation rules", e)
            Result.retry()
        }
    }

    private fun getDatabaseWithFallback(context: Context): AgenticDatabase {
        return try {
            AgenticDatabase.getInstance(context)
        } catch (e: Exception) {
            Log.w(TAG, "Database init failed in worker, using in-memory fallback", e)
            AgenticDatabase.getInMemoryInstance(context)
        }
    }

    private suspend fun triggerTimeRule(rule: com.agenticos.agent.models.AutomationRule) {
        // Create a TIME trigger with current time data
        val trigger =
            AutomationTrigger(
                type = "TIME",
                data = mapOf<String, String>("cron" to (rule.cronExpression ?: "")),
            )

        // Execute the rule directly - create minimal tool registry for worker
        val toolRegistry = ToolRegistry(applicationContext, null)
        try {
            val actions =
                kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .decodeFromString(
                        kotlinx.serialization.builtins.ListSerializer(
                            com.agenticos.agent.models.ActionSpec.serializer(),
                        ),
                        rule.actionsJson,
                    )

            for (action in actions) {
                try {
                    val result = toolRegistry.executeWithAction(action, trigger)
                    if (!result.success) {
                        Log.w(TAG, "Automation action failed for rule '${rule.name}': ${action.tool} - ${result.error}")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error executing automation action for rule '${rule.name}': ${action.tool}", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing automation rule '${rule.name}'", e)
        }
    }
}
