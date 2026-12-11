# SECURITY REMEDIATION — Secrets Already in Git History

## CRITICAL: Your keystore passwords are exposed in git history

**As of the last commits, `local.properties` and `release.keystore` were pushed to `origin/main`.**

- `local.properties` contained `KEYSTORE_PASSWORD` and `KEY_PASSWORD` (both 17 chars).
- `release.keystore` contained your **private signing key** (the actual cryptographic key for signing releases).

### Immediate actions required

#### Option A: If the app was published to Google Play Store (or planned to be)

1. **DO NOT** rotate the keystore passwords yet — it would break future Play Store updates.
2. **Rotate the keystore password only** using `keytool`:
   ```bash
   cd /Users/gouthamsai/opencode_1/Agentic_OS/android-app
   keytool -storepasswd -keystore release.keystore -new <new-password>
   # Also rotate key password if needed:
   keytool -keypasswd -keystore release.keystore -alias release -new <new-key-pass>
   ```
   Update `gradle.properties` (not tracked).

#### Option B: If NOT yet published (or you don't care about future updates)

1. **Delete the existing release.keystore** safely.
2. Regenerate with a strong password:
   ```bash
   cd /Users/gouthamsai/opencode_1/Agentic_OS/android-app
   keytool -genkey -v -keystore release.keystore \
       -alias release -keyalg RSA -keysize 2048 -validity 10000 \
       -storepass $(openssl rand -base64 32) \
       -keypass $(openssl rand -base64 32) \
       -dname "CN=Agentic OS Release, OU=Development, O=Agentic OS, L=Remote, ST=NA, C=US"
   ```

#### Purge git history of secrets

```bash
cd /Users/gouthamsai/opencode_1/Agentic_OS

# Install git-filter-repo if not present
pip install git-filter-repo

# Remove local.properties from ALL history
git filter-repo --invert-paths --path android-app/local.properties

# Remove release.keystore from ALL history
git filter-repo --invert-paths --path android-app/release.keystore

# Force-push the rewritten history
git push --force --all
git push --force --tags
```

After force-pushing, verify:
```bash
git log --oneline --all -- android-app/local.properties  # should show "nothing found"
git log --oneline --all -- android-app/release.keystore  # should show "nothing found"
```

Then regenerate your fork/clone if you have it locally.

---

## Fixes applied to the codebase

1. **`.gitignore` updated** to include:
   - `gradle.properties` (where secrets now live)
   - `local.properties` (backup source)
   - `release.keystore`, `*.keystore`, `*.bak`, `*.tmp`, `.env*`
   - `models/` (Gemma .tflite files)

2. **`settings.gradle.kts`** — loads gitignored property files (`gradle.properties`, `local.properties`, `gradle-local.properties`) into project properties so `findProperty()` reads them correctly.

3. **`gradle.properties.example`** (tracked) — template with placeholders for all required secrets.

4. **`LOCAL_SECRETS_README.md`** — updated documentation explaining exact loading flow.

5. **`create_keystore.sh` / `generate_keystore.sh`** — still have hardcoded `android` password (weak). Consider updating to:
   ```bash
   KEYSTORE_PASSWORD="${KEYSTORE_PASSWORD:-$(openssl rand -hex 16)}"
   ```

6. **`gradle.properties` on disk** — contains only comments (no real passwords). Copy `gradle.properties.example` → `gradle.properties` and fill in:
   - `KEYSTORE_PASSWORD`
   - `KEY_PASSWORD`
   - `RELEASE_KEY_ALIAS=release`
   - `PICOVOICE_ACCESS_KEY` (optional)
   - `GEMMA_2B_MODEL_HASH` (from `shasum -a 256` after download)
   - `HF_MODEL_TOKEN` (your HuggingFace read token)

---

## Workflow going forward

| Secret | Storage Location | How it's read |
|--------|------------------|---------------|
| Keystore passwords | `gradle.properties` (gitignored) | `findProperty("KEYSTORE_PASSWORD")` |
| Picovoice key | `gradle.properties` | `findProperty("PICOVOICE_ACCESS_KEY")` in build.gradle.kts |
| HF token / model hash | `gradle.properties` | `findProperty("HF_MODEL_TOKEN")` / `findProperty("GEMMA_2B_MODEL_HASH")` |
| CI signing | GitHub Secrets | `${{ secrets.KEYSTORE_PASSWORD }}` in workflow |

CI workflow (`.github/workflows/build-release.yml`) already uses GitHub Actions secrets for CI builds — no changes needed there.

---

## Final checklist

- [ ] Purge secrets from git history (filter-repo / BFG)
- [ ] Force-push rewritten history
- [ ] Rotate/release keystore if already published
- [ ] Create new `gradle.properties` from `gradle.properties.example` with real values
- [ ] Delete/recreate `local.properties` (remove old passwords from it)
- [ ] Test debug build (`./gradlew assembleDebug`)
- [ ] Test release build (`./gradlew assembleRelease`)

**Never run:** `git add .` without verifying `git status --short` first.