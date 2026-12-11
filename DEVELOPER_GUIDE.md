# Developer Guide - Agentic OS

## Architecture Overview

```
┌─────────────────┐
│  MainActivity   │  UI Entry Point
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│ForegroundService │  Agent Core Loop
└────────┬────────┘
         │
    ┌────┼────┐
    ▼    ▼    ▼
  STT   LLM   TTS
    │    │    │
    ▼    ▼    ▼
 Command  Parse   Speak
    │     │      │
    ▼─────┼──────┘
          ▼
       Tools
          │
          ▼
      Actions
```

## Key Files

| File | Purpose |
|------|---------|
| `MainActivity.kt` | Onboarding UI |
| `AgentForegroundService.kt` | Core loop |
| `LLMManager.kt` | Command parsing |
| `tools/Tools.kt` | All 15 tools |
| `data/Database.kt` | Encrypted storage |
| `kg/` | Knowledge graph |
| `media/` | Media player |
| `communication/` | Unified inbox |

## Adding a New Tool

1. Extend `BaseTool` in `tools/Tools.kt`:
```kotlin
class NewTool(context: Context) : BaseTool(
    name = "new_tool",
    description = "Does something",
    requiredPermissions = listOf("permission")
) {
    override suspend fun doExecute(params: Map<String, String>): ToolResult {
        return try {
            // Your logic
            ToolResult(name, true, summary = "Done")
        } catch (e: Exception) {
            ToolResult(name, false, error = e.message)
        }
    }
}
```

2. Register in `ToolRegistry.init()`:
```kotlin
register(NewTool(context))
```

## Testing

```bash
# Unit tests
./gradlew test

# Instrumented tests
./gradlew connectedAndroidTest

# Run specific test
./gradlew connectedAndroidTest --tests "com.agenticos.agent.KnowledgeGraphTest"
```

## Debugging

### Check Database Encryption
```kotlin
val passphrase = AgenticDatabase.getOrCreatePassphrase(context)
Log.d("DB", "Passphrase size: ${passphrase.size}")
```

### Monitor LLM Performance
```kotlin
Log.d("LLM", "Parsing: $command")
Log.d("LLM", "Result: ${response.toolCall?.tool}")
```

### Voice Pipeline Debug
```bash
# Enable voice logging
adb shell setprop log.tag.VoiceManager VERBOSE
```

## Known Limitations

1. Screen reading accuracy: 70-85%
2. Call audio interception: Not possible without root
3. Battery impact: 10-15%/day typical
4. Play Store: Not recommended (AccessibilityService)

## Contributing

1. Fork repo
2. Create feature branch
3. Run tests
4. Submit PR

```
