# Agentic OS - Android Release

## Overview

Agentic OS is an Android application with on-device AI capabilities, accessibility services, and notification processing.

## Building the App

### Debug Build
```bash
cd android-app
./gradlew assembleDebug
```

### Release Build (Local)
```bash
cd android-app
# Set keystore properties
export KEYSTORE_PASSWORD=your_password
export KEY_PASSWORD=your_key_password
./gradlew assembleRelease
```

## Release Process

### 1. Create Version Tag
```bash
git tag -a v1.0.0 -m "Agentic OS v1.0.0"
git push origin v1.0.0
```

### 2. GitHub Secrets Configuration

Before the first release, configure these secrets in your GitHub repository:

- `KEYSTORE_BASE64` - Base64-encoded keystore file
- `KEYSTORE_PASSWORD` - Keystore password
- `KEY_PASSWORD` - Key password  
- `KEY_ALIAS` - Key alias (default: release)

To generate keystore and encode:
```bash
# Generate keystore
keytool -genkeypair -v -keystore release.keystore \
  -alias release -keyalg RSA -keysize 2048 \
  -validity 10000 -storepass AgentIC2024Secure \
  -keypass AgentIC2024Secure -dname "CN=Agentic OS Release"

# Encode for GitHub
base64 -i release.keystore
```

### 3. Automated Build

GitHub Actions will automatically:
1. Build the release APK
2. Sign with your keystore
3. Create a GitHub Release
4. Upload the signed APK

## Security Features

### Secure Database
- SQLCipher encryption with key derivation from Android ID + SecureRandom
- No hardcoded passphrases
- Key stored in app-private directory with XOR obfuscation

### Password Management
- No hardcoded keystore passwords in source code
- Keys loaded from environment variables or GitHub secrets
- Debug builds don't require signing

### ProGuard Rules
Comprehensive rules for:
- Room + SQLCipher
- Hilt DI
- kotlinx.serialization
- MediaPipe
- ML Kit
- Porcupine wake word
- OkHttp + Retrofit

## Project Structure

```
android-app/
├── app/                    # Main application module
│   ├── src/main/java/com/agenticos/agent/
│   │   ├── accessibility/    # Accessibility services
│   │   ├── data/             # Room database
│   │   ├── llm/              # Language model integration
│   │   ├── models/           # Data models
│   │   ├── service/          # Foreground service
│   │   ├── tools/            # Agent tools
│   │   ├── utils/            # Utility classes
│   │   └── voice/            # Speech recognition
│   └── proguard-rules.pro    # Release optimization rules
├── .github/workflows/
│   └── build-release.yml     # CI/CD workflow
├── local.properties          # Local SDK/keystore (gitignored)
└── release.keystore          # Local keystore (gitignored)
```

## Requirements

- Android SDK 34+
- Java 17
- Minimum Android: 29 (Android 10)
- Target Android: 34

## Permissions

The app requires:
- Notification Access (NotificationListenerService)
- Accessibility Service
- Foreground Service
- Storage access for ML models