# Privacy Policy - Agentic OS

**Last Updated:** 2026-12-06

## Your Privacy Matters

Agentic OS is built for privacy-first users. We believe your conversations and data belong to you.

## Data We Collect

### On-Device Data (Always Encrypted)
- Voice commands and responses
- Automation rules and triggers
- Conversation history
- Personal knowledge graph
- Media preferences

### We Do NOT Collect
- Audio recordings beyond processing
- Conversation content to cloud services
- Analytics or usage statistics
- Crash reports (unless you opt-in)
- Personal identifiers

## How We Protect Your Data

### SQLCipher Encryption
All database contents are encrypted using SQLCipher 4.5.0 with:
- Android Keystore-managed AES-256 keys
- Hardware-backed key storage
- Transparent encryption/decryption

### No Hardcoded Secrets
All sensitive values derive from:
- Device-specific keys
- User biometric authentication
- User-provided API keys (for web search)

## Data Export & Deletion

You control your data completely:

### Export
```kotlin
val exporter = DataExportManager(context)
val jsonFile = exporter.exportAllData()
// File contains all your data in JSON format
```

### Delete
```kotlin
val exporter = DataExportManager(context)
exporter.deleteAllData() // Complete wipe
```

### Selective Delete
```kotlin
exporter.deleteConversationMemory(olderThanDays = 30) // Keep last 30 days
```

## Permissions We Use

| Permission | Why | Required |
|------------|-----|----------|
| SEND_SMS | Auto-reply and messaging | Yes |
| CALL_PHONE | Place calls | Yes |
| RECORD_AUDIO | Voice commands | Yes |
| ACCESS_FINE_LOCATION | Location-aware automation | Yes |
| BIND_ACCESSIBILITY_SERVICE | Screen reading | Yes |
| BIND_NOTIFICATION_LISTENER_SERVICE | Notification access | Yes |

## Web Search

Web search uses:
- Jsoup HTML scraping (no Google API key required)
- Local LLM summarization
- Results never stored

## Contact

For privacy questions: privacy@agenticos.ai

---

**MIT License - No Hidden Costs**
