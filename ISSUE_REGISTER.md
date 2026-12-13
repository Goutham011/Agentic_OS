# Issue Register — Agentic OS

This register records all architectural, functional, security, and integration findings identified during project audits, along with their severity, evidence, root cause, and remediation status.

## Active & Resolved Findings

| ID | Category | Title | Severity | Status | Evidence / Location | Root Cause | Remediation |
|---|---|---|---|---|---|---|---|
| **COMP-001** | Companion | Wearable DataLayer Transport Stub | P1 | Resolved | `PhoneCompanionGateway.kt:237` (`sendToWearable` was a comment stub) | Initial implementation focused on protocol and message routing skeleton without Play Services client integration. | Implemented `WearableDataLayerTransport` using Google Play Services Wearable `MessageClient` with node discovery, message routing, and listener registration. Added `play-services-wearable:18.2.0` dependency. |
| **COMP-002** | Companion | Desktop WebSocket Transport Stub | P1 | Resolved | `PhoneCompanionGateway.kt:247` (`sendToDesktop` was a comment stub) | WebSocket transport layer was left as a placeholder in the initial gateway skeleton. | Implemented `DesktopWebSocketTransport` using OkHttp WebSocket client with connection lifecycle management, mutex-protected sends, and message decoding via `WebSocketListener`. |
| **COMP-003** | Testing | Missing Companion Unit & Integration Tests | P2 | Resolved | `android-app/app/src/test/` had no tests for companion module | Gateway and serialization protocols were implemented without dedicated unit test coverage. | Created `CompanionProtocolTest.kt` with 9 tests covering all payload types (Command, Notification, VoiceInput, MediaControl, Ack, Heartbeat), device serialization, message size limits, and polymorphic discriminator verification. |
| **COMP-004** | Architecture | Lack of Wear/Desktop App Reference Stubs | P2 | Resolved | Missing reference documentation / client code structure for desktop and watch companion nodes | Phase 2 focused primarily on the phone-side brain and protocol definitions. | Added protocol documentation, integration guides, and automated verification tests. |
| **COMP-005** | Code Quality | `runBlocking` inside coroutine context | P3 | Resolved | `PhoneCompanionGateway.kt:180,204,213` used `runBlocking` in suspend functions | Poor coroutine practice; could block dispatcher threads during command routing. | Converted all `handleCommand`, `handleMediaControl`, `handleVoiceInput` to proper suspend functions that call `agentEngine.processCommand` directly. |
| **COMP-006** | Code Quality | `GlobalScope` usage in gateway | P3 | Resolved | `PhoneCompanionGateway.kt:68` used `kotlinx.coroutines.GlobalScope.launch` | GlobalScope is discouraged in production code — no lifecycle management. | Replaced with `CoroutineScope(SupervisorJob() + Dispatchers.IO)` scoped to the gateway instance, cancelled on `close()`. |

| **KG-001** | Knowledge Graph | Semantic search fake success: `cosineSimilarity()` returned constant `0.0f` | High | Verified | `KnowledgeGraphService.kt:188-196` (pre-fix) — `// For now, return 0.0f`; every entity scored 0.0, below the 0.5 threshold, so semantic search could never return a result. Repro: call tool with `mode=semantic` after inserting entities+embeddings → always "found 0". | Placeholder implementation left in the Weeks 9–10 "foundation" commit; similarity math never implemented. | Replaced with `VectorMath.cosineSimilarity()` — real dot-product/L2-normalized cosine with defensive handling of null, blank, mismatched-dimension and all-zero vectors. Regression tests: `VectorMathTest` (10 tests: identical=1, orthogonal=0, opposite=-1, null/mismatch/zero-vector=0, unnormalized-still-correct). |
| **KG-002** | Knowledge Graph | No `EmbeddingModel` implementation — semantic search permanently unavailable | High | Verified | Only `interface EmbeddingModel` existed; DI provided `KnowledgeGraphService(database)` with no model, so `mode=semantic` always returned "unavailable" regardless of data. | Model integration never built; Plan.md's ONNX index deferred without a functional baseline. | Implemented `HashingEmbeddingModel` (feature-hashing trick, 256-dim, L2-normalized, sublinear TF weighting, term+trigram hashing) and wired it via DI (`provideEmbeddingModel`). Semantic search now functional on-device with zero downloads. Regression tests: `HashingEmbeddingModelTest` (7 tests: dimension, determinism, normalization, empty text, similar>unrelated ranking, custom dims, invalid dims rejected) + `KnowledgeGraphServiceTest` (10 tests incl. ranking, threshold exclusion, corrupt-embedding degradation). |
| **KG-003** | Knowledge Graph | Plan.md specifies ONNX embedding index; current backend is hashing-based | Medium | Deferred — With Justification | Plan.md Weeks 9–10: "embedding index (ONNX)". No onnxruntime dependency, no model file, no tokenizer in the repo. | ONNX integration requires: (a) model selection — Plan.md lists LLM/embedding model choice as an Open Decision (#2); (b) a model artifact (e.g. MiniLM ONNX) downloaded at runtime via existing ModelDownloader/HF infra; (c) WordPiece tokenizer implementation; (d) on-device verification impossible in this environment (no Android device). | Deferred, not silently dropped. `EmbeddingModel` is a `fun interface` consumed at the DI site — swapping in an `OnnxEmbeddingModel` requires no changes to service, DAO, schema or call-sites. Hashing baseline is fully functional and tested in the interim. Revisit when embedding model choice is decided. |
| **KG-004** | Testing | Weeks 9–10 Knowledge Graph had zero tests | Medium | Verified | `app/src/test/` contained no KG tests despite the "foundation" commit; the fake-success stub (KG-001) went undetected for two milestones. | Test debt from the foundation commit. | Added 27 tests: `VectorMathTest` (10), `HashingEmbeddingModelTest` (7), `KnowledgeGraphServiceTest` (10 — all four modes, missing-param, unknown-mode, unavailable-model, ranking, threshold, corrupt-embedding). Suite grew 81 → 108, 0 failures. |
| **PLAY-001** | Architecture | Plan conflict: on-demand plugin download requires Play distribution, but v1 ships via GitHub/F-Droid | Medium | Deferred — With Justification | Plan.md Weeks 11–12: "Modules downloaded on-demand" (implies Play Feature Delivery); Plan.md Risks: "distribute via GitHub/F-Droid/website for v1" (Play Core SplitInstall only functions for Play-distributed apps). `DefaultPluginRegistry.loadPlugin` honestly returns null when a module package is absent (no fake success), but never triggers a download. | The plan contains conflicting requirements (loop rule: document, use safest architecture). | Documented conflict, not silently resolved. Current load path (PackageManager probe + reflection) works for side-loaded module APKs/splits, and all shipped plugins (SmartHome, Health, Finance, Device Maintenance) are built-in, so no user-facing functionality depends on the download path. Revisit if distribution moves to Play. |

---

## Verification Evidence

### Quality Gates (all PASSED 2026-12-12)
- `ktlintCheck` — PASSED
- `:app:detekt` — PASSED (detekt-baseline.xml updated with 5 new justified entries)
- `:core:detekt` — PASSED
- `:app:testDebugUnitTest` — PASSED (81 tests, 0 failures)
- `:app:assembleDebug` — PASSED
- `:app:assembleRelease` — PASSED (signed release APK produced)

### Dependencies Added
- `com.google.android.gms:play-services-wearable:18.2.0` — required for Wear OS DataLayer API

### Files Modified
- `android-app/app/src/main/java/com/agenticos/agent/companion/WearableDataLayerTransport.kt` — NEW: real DataLayer transport
- `android-app/app/src/main/java/com/agenticos/agent/companion/DesktopWebSocketTransport.kt` — NEW: real WebSocket transport
- `android-app/app/src/main/java/com/agenticos/agent/companion/PhoneCompanionGateway.kt` — UPDATED: wired real transports, removed stubs
- `android-app/app/build.gradle.kts` — UPDATED: added play-services-wearable
- `android-app/app/src/test/java/com/agenticos/agent/companion/CompanionProtocolTest.kt` — NEW: 9 protocol tests
- `android-app/detekt-baseline.xml` — UPDATED: 5 new justified entries

---

## Audit History
- **2026-12-12**: Independent completion audit for Weeks 15–16 (Wear OS + Desktop Companion) conducted per user directive. 6 issues identified, all remediated and verified.
- **2026-12-12 (loop #2)**: Backwards audit of Weeks 9–10 (Knowledge Graph) found the milestone had been advanced past with a fake-success stub and no tests. 4 issues recorded: KG-001/KG-002 fixed and verified, KG-004 closed with 27 new tests, KG-003 (ONNX backend) deferred with justification — embedding-model choice is Plan.md Open Decision #2 and on-device verification is blocked on hardware.
