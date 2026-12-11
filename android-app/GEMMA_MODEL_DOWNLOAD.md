# Gemma 2B Model Download Instructions

## Overview

This document explains how to download and integrate the Gemma 2B int8 model for Android in-app LLM inference via MediaPipe.

**Model Details:**
- **Name:** Gemma 2B IT (quantized int8)
- **Size:** ~2.5GB
- **Format:** .tflite (TensorFlow Lite)
- **Quantization:** int8 (weights) with dynamic quantization
- **Use Case:** On-device LLM inference for Agentic_OS voice assistant

---

## Step 1: Accept the HuggingFace License

The Gemma models require license acceptance:

1. Go to: https://huggingface.co/litert-community/Gemma2-2B-IT
2. Click "Agree and access repository"
3. Log in with your HuggingFace account (or create one)

---

## Step 2: Download the Model

Choose one of these methods:

### Method A: Direct Download (via terminal)

```bash
# Create models directory
mkdir -p ~/agentic_os_models

# Download the model
curl -L -o ~/agentic_os_models/gemma_2b_int8.tflite \
  "https://huggingface.co/litert-community/Gemma2-2B-IT/resolve/main/Gemma2-2B-IT_seq128_q8_ekv1280.tflite" \
  --header "Authorization: Bearer YOUR_HF_TOKEN" \
  --retry 3 --retry-delay 5

# Alternative file (multi-prefill variant, larger context):
# curl -L -o gemma_2b_int8.tflite \
#   "https://huggingface.co/litert-community/Gemma2-2B-IT/resolve/main/Gemma2-2B-IT_multi-prefill-seq_q8_ekv1280.tflite"
```

### Method B: Using HuggingFace CLI

```bash
# Install HF CLI
pip install huggingface_hub

# Login (will prompt for token)
huggingface-cli login

# Download
huggingface-cli download litert-community/Gemma2-2B-IT \
  Gemma2-2B-IT_seq128_q8_ekv1280.tflite \
  --local-dir ~/agentic_os_models \
  --local-dir-use-cache-folder no
```

### Method C: Manual Download via Browser

1. After accepting the license, click the file:
   - https://huggingface.co/litert-community/Gemma2-2B-IT/tree/main
2. Click the file `Gemma2-2B-IT_seq128_q8_ekv1280.tflite`
3. Click "Download" (or use browser dev tools to get direct URL)

**Required HF Token:** Get it from https://huggingface.co/settings/tokens

---

## Step 3: Compute SHA-256 Hash

```bash
# Compute the hash
shasum -a 256 ~/agentic_os_models/gemma_2b_int8.tflite

# Example output:
# abc123def456...  gemma_2b_int8.tflite
```

---

## Step 4: Configure the Hash in Build

Add the hash to your build configuration:

### Option A: local.properties (recommended)

Create or edit `android-app/local.properties` (git-ignored):

```properties
GEMMA_2B_MODEL_HASH=<your-sha256-hash>

# Optional: read-only HF token so the APP can download the gated model itself on first run
# (without it, the in-app download gets 401 and only pre-installed models work)
HF_MODEL_TOKEN=hf_...
```

### Option B: Environment Variable

```bash
export GEMMA_2B_MODEL_HASH=abc123def4567890abcdef1234567890abcdef1234567890abcdef1234567890
```

---

## Step 5: Build and Install

```bash
cd /Users/gouthamsai/opencode_1/Agentic_OS/android-app
./gradlew assembleDebug
# Install on device or emulator
```

---

## Step 6: First Run Model Download (Optional)

If you want the app to download the model on first run:

1. The `ModelDownloader` class will automatically attempt download if the model is not present
2. The download happens in `filesDir/models/` on the device
3. Progress is tracked via `ModelDownloader.progress` StateFlow

**Note:** The in-app download requires HF authentication. For personal use, pre-downloading the model and installing it with the app is recommended.

---

## File Verification

To verify the downloaded file integrity:

```bash
# Check file size
ls -la ~/agentic_os_models/gemma_2b_int8.tflite

# Expected size: ~2,587 MB

# Verify it's a valid TFLite file
file ~/agentic_os_models/gemma_2b_int8.tflite
# Should show: TensorFlow Lite model

# Check first few bytes (TFLite header)
xxd -l 32 ~/agentic_os_models/gemma_2b_int8.tflite
```

---

## Alternative Models (if Gemma 2B is not accessible)

### Gemma 3 1B (4GB+ RAM devices)

- **URL:** `https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/main/gemma3-1b-it-int8-web.task`
- **Size:** ~1.2GB
- **Format:** .task (LiteRT format, works with MediaPipe tasks-genai)
- **Note:** Requires license acceptance at https://huggingface.co/litert-community/Gemma3-1B-IT

### Gemma 3n E2B (smallest available)

- **URL:** `https://huggingface.co/google/gemma-3n-E2B-it-litert-lm/resolve/main/gemma-3n-E2B-it-int4-Web.litertlm`
- **Size:** ~1.9GB
- **Format:** .litertlm (LiteRT format)
- **Note:** Also requires license acceptance

---

## Technical Details

### Model Architecture

- **Type:** Transformer decoder-only
- **Parameters:** 2.6B
- **Context Window:** 2048 tokens (seq128 variant) or 8192 tokens (multi-prefill variant)
- **Quantization:** Weight quantization to int8 for ~50% size reduction
- **KV Cache:** 1280 attention heads

### Android Integration

The model is loaded via MediaPipe LlmInference:

```kotlin
val options = LlmInferenceOptions.builder()
    .setModelPath("/data/user/0/com.agenticos.agent/files/models/gemma_2b_int8.tflite")
    .setMaxTokens(512)
    .setTopK(40)
    .setTemperature(0.7f)
    .build()

val llm = LlmInference.createFromOptions(context, options)
val response = llm.generateResponse("Your prompt here")
```

### Memory Requirements

- **Model Size:** ~2.5GB on disk
- **RAM Usage:** ~4-6GB during inference (with KV cache)
- **Android Recommendations:** 8GB+ RAM for comfortable operation

---

## Troubleshooting

### "Download failed: HTTP 401"

This means you haven't accepted the Gemma license on HuggingFace. Complete Step 1.

### "Hash mismatch" after download

The file might be corrupted or you're using a different model file. Recompute the hash after download.

### "Model too large for device"

The 2.5GB model requires ~4GB+ RAM for inference. Consider:
- Gemma 3 1B (~1.2GB)
- Reduce KV cache size
- Use lower max tokens

### MediaPipe fails to load .task files

The app is built for `.tflite` format. If you need to use `.task` files, you'll need to rebuild the app with the appropriate MediaPipe LiteRT-LM integration.

---

## References

- [MediaPipe LLM Inference Docs](https://developers.google.com/edge/mediapipe/solutions/genai/llm_inference)
- [LiteRT-LM Documentation](https://developers.google.com/edge/litert-lm)
- [Gemma 2B Model Card](https://huggingface.co/litert-community/Gemma2-2B-IT)
- [Gemma License Terms](https://huggingface.co/spaces/google/Gemma-License-Terms)