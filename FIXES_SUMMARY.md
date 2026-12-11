# Agentic OS Android App - Fixes and Testing Summary (2026-12-09)

## Original Problem
After downloading the APK to T-Mobile device, the app:
1. Showed only a "Finish" button during onboarding
2. Closed completely when "Finish" was pressed
3. Had no mic button or home screen after onboarding
4. Did not respond to "Hey Agent" voice wake word

## Root Causes Identified
1. **Onboarding flow immediately finished** - `startAssistant()` called `finish()` after starting service
2. **No home screen** - App lacked post-setup UI entirely
3. **Wrong SharedPreferences XML format** - Hand-written format incompatible with Android 14+ parser
4. **Manifest service class paths incorrect** - Pointed to root package, classes in subpackages
5. **FGS type mismatch** - Hardcoded hex constants didn't match manifest declaration
6. **kotlinx-serialization API issues** - Version-specific imports and sealed `SerializersModule`

## Fixes Applied

### 1. MainActivity.kt
- Removed early `finish()` call
- Added complete `HomeAssistantScreen` composable with:
  - Large circular mic button (push-to-talk)
  - "Wake word: On/Off" toggle button
  - "Stop" button
  - Text input field with "Send" button
  - "Redo setup" link
  - Status text ("Connecting to the assistant...", "Listening...", "Ready...", etc.)
- Added `setupCompleted` SharedPreferences check
- Added `LocalBroadcastManager` receiver for service status updates

### 2. AgentForegroundService.kt
- Fixed `ACTION_SUBMIT_TEXT` broadcast receiver
- Added idempotent `startHotwordIfIdle()` 
- Fixed inverted `toggleHotword()` logic
- Added `broadcastAgentResponse()` on both LLM response paths
- Replaced hardcoded FGS type constants with `Service.FOREGROUND_SERVICE_TYPE_*`
- Added "Wake Word On/Off" and "Stop Listening" notification actions

### 3. AndroidManifest.xml
- Corrected service class names:
  - `.service.AgentForegroundService`
  - `.accessibility.ScreenReaderAccessibilityService`
  - `.accessibility.NotificationListenerServiceImpl`

### 4. proguard-rules.pro
- Fixed `\$` escape issues that broke R8
- Fixed `ai.picoviece` → `ai.picovoice` typo

### 5. gradle.properties
- Added `PICOVOICE_ACCESS_KEY` (blank) with comment
- Added `PICOVOICE_KEYWORD=jarvis` (wake word disabled until key configured)

### 6. JsonProvider.kt
- Fixed `SerializersModule` subclass - sealed class, use `serializersModuleOf()`
- Corrected `RectKSerializer` implementation for `kotlinx-serialization` 1.6.3
- Added `@OptIn(kotlinx.serialization.InternalSerializationApi::class)`

### 7. strings.xml
- Updated "say 'Hey Agent'" → "say the wake word"

## Testing Environment
- **Emulator**: `emulator-5554` (Pixel 6, Android 14, arm64-v8a, AVD `agentic_test`)
- **Build**: Release APK at `app/build/outputs/apk/release/app-release.apk` (57M)
- **Permissions granted**: RECORD_AUDIO, CAMERA, POST_NOTIFICATIONS, SMS, Location, Overlay, Usage Stats
- **Wake word**: Disabled (empty `PICOVOICE_ACCESS_KEY`)

## Current Status
✅ **Home screen displays correctly** - Verified via screenshot
✅ **Mic button visible** - Large circular purple button with white mic icon
✅ **Service running** - PID 8730 (`u0_a192`), foreground state
✅ **Build successful** - All compilation errors resolved

## Remaining Notes
- Wake word requires configured `PICOVOICE_ACCESS_KEY` 
- Microphone FGS blocked in background; uses DATA_SYNC fallback
- TTS engine not fully available on this emulator (speech output may not work)
- Hotword detection gracefully degrades with warning when unavailable

## For User Testing
Run the `app-release.apk` on Android device/emulator:
1. Complete 7-step onboarding (permissions + accessibility)
2. Tap "Start Assistant" on step 7
3. Home screen should appear with mic button ready
4. Tap mic button OR type commands in the text field