---
name: android-service-init
description: Safe initialization for Android foreground services with graceful degradation
author: Claude Code
version: 1.0.0
---

# Android Foreground Service Safe Initialization Skill

## Purpose
Prevent crashes in Android foreground services by implementing safe initialization patterns with graceful error handling and user-friendly notifications.

## When to Use
- Android app has a ForegroundService that crashes on startup
- Database or hardware component initialization fails
- Service needs to run without critical dependencies
- Need to show user-friendly error instead of crash

## Problem Pattern
```kotlin
class MyService : Service() {
    private lateinit var database: MyDatabase
    
    override fun onCreate() {
        super.onCreate()
        database = MyDatabase.getInstance(this) // Can crash!
        // ... more initialization
    }
}
```

## Solution Pattern
```kotlin
class MyService : Service() {
    private var database: MyDatabase? = null
    
    override fun onCreate() {
        try {
            initializeComponents()
            startForegroundWithNotification()
        } catch (e: Exception) {
            showErrorNotification("Failed to start")
        }
    }
    
    private fun initializeComponents(): Boolean {
        database = runCatching { MyDatabase.getInstance(this) }.getOrNull()
        return database != null || continueWithoutDatabase()
    }
}
```

## Implementation Steps

1. **Make dependencies nullable**
   - Change `lateinit var` → `var`
   - Use nullable types for safe access

2. **Wrap in try-catch**
   - Protect entire `onCreate()`
   - Handle per-component initialization

3. **Add error notification**
   - Show user-friendly message
   - Don't crash, just log

4. **Implement graceful degradation**
   - Use `runCatching { }.getOrNull()`
   - Provide fallbacks for missing components

5. **Null-safe access**
   - Use `?.` operator
   - Check availability before use

## Key Code Patterns

### Safe Database Initialization
```kotlin
database = try {
    MyDatabase.getInstance(context)
} catch (e: Exception) {
    Log.w(TAG, "Database failed, continuing", e)
    null
}
```

### Safe Component Initialization
```kotlin
llmManager = runCatching { LLMManager(this) }.getOrNull()
toolRegistry = runCatching { ToolRegistry(this) }.getOrNull()
```

### Error Notification
```kotlin
private fun showErrorNotification(message: String) {
    val notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("App Error")
        .setContentText(message)
        .setSmallIcon(R.drawable.ic_error)
        .build()
    
    getSystemService(NotificationManager::class.java)
        .notify(9999, notification)
}
```

### Null-Safe Usage
```kotlin
// Before
llmManager.inferWithContext(text, context)

// After
llmManager?.inferWithContext(text, context)

// Or with fallback
val result = llmManager?.inferWithContext(text, context) 
    ?: showError("AI engine unavailable")
```

## Common Android Service Types to Apply

- **Foreground Services** (like AgentForegroundService)
- **Background Services** with database access
- **IntentServices** with network calls
- **Bound Services** with hardware components

## Testing Checklist

- [ ] App starts without crash
- [ ] Service becomes foreground
- [ ] Database errors show notification (not crash)
- [ ] All components work when available
- [ ] App degrades gracefully when components fail
- [ ] Logs show initialization flow

## Example: Fixed AgentForegroundService

See modified files in this project:
- `AgentForegroundService.kt` - Safe initialization implementation
- `VoiceManager.kt` - Null-safe component management
- `Database.kt` - Fallback without `allowMainThreadQueries()`

## Related Skills
- `android-lifecycle` - Android lifecycle management
- `room-database` - Room database best practices
- `error-handling` - General error handling patterns

## References
- Android Service lifecycle: https://developer.android.org/guide/components/services
- Room database best practices: https://developer.android.com/topic/libraries/architecture/databases
- Error handling in Kotlin: https://kotlinlang.org/docs/exceptions.html