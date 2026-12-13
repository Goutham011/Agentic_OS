# Audit Comparison — Current State vs COMPLETE_AUDIT_20261211.md

**Date:** 2026-12-12
**Baseline document:** `COMPLETE_AUDIT_20261211.md` (independent completion audit, 2026-12-11)
**Comparison scope:** Every finding in the baseline audit, re-verified against the live repository on 2026-12-12. No claim in this document is taken from either document's narrative — each row cites a command run or file inspected on the current tree.

---

## 1. Verdict

**UPGRADE** — on every axis the baseline audit scored low for reasons reachable from the codebase (security, deployment, architecture, scope). The two lowest scores — Performance (4/10) and the rule-based LLM — remain open because they are gated on `Plan.md` Open Decision #2 (model selection) and on physical hardware, not on code.

Estimated production-readiness average: **~6.9 vs 6.1** at baseline (assessment, not re-scored by an independent audit).

| Axis | Baseline | Current | Direction |
|---|---|---|---|
| Security | 6 | ~8 | Upgrade |
| Deployment | 4 | ~6 | Upgrade |
| Architecture | 7 | ~8 | Upgrade |
| Testing | 6 | ~7 | Upgrade |
| Functional | 6 | ~7 | Upgrade |
| Performance | 4 | 4 | Unchanged |
| UX | 5 | 5 | Unchanged |

---

## 2. Baseline Findings — Resolution Status (all re-verified today)

| # | Baseline finding (2026-12-11) | Severity then | Status now | Verification evidence (run 2026-12-12) |
|---|---|---|---|---|
| 1 | SEC-CRED-gradle **P1 OPEN** — signing passwords + HF token in tracked `gradle.properties` | P1 | **Resolved** | `git ls-files` returns nothing for `android-app/gradle.properties` and `android-app/release.keystore` — both untracked; history purged (releases + 7 tags deleted) |
| 2 | 32 tracked `.gradle/` cache files | P2 | **Resolved** | `git ls-files \| grep -c "\.gradle/"` → `0` |
| 3 | 51 dead test files in `tests/` | P2 | **Resolved** | `tests/` directory no longer exists; `git ls-files tests/` → 0 |
| 4 | R-3: "Remove Hilt DI or implement injection" | P2 | **Implemented** | `AgentModule.kt` provides full DI: `KnowledgeGraphService`, `EmbeddingModel`, `PluginRegistry`, `PhoneCompanionGateway`, all `@Singleton`/`@Provides` |
| 5 | Knowledge Graph = database stub | — | **Real implementation** | Entity/relation/observation Room schema; `VectorMath.cosineSimilarity()` with real dot-product/L2-normalized math; functional `HashingEmbeddingModel` wired via DI |
| 6 | No plugin / maintenance / companion systems | — | **4 new subsystems** | Plugin System (W11–12), Device Maintenance Suite (W13–14), Wear OS DataLayer + desktop WebSocket transports (W15–16) |
| 7 | 70/70 unit tests across 6 files | — | **108/108 across 11 files** | Fresh count from `app/build/test-results/testDebugUnitTest/*.xml` (breakdown in §3) |
| 8 | Deployment 4/10 — tracked secrets, dirty tree, non-reproducible pipeline | — | **Reproducible green pipeline** | Full gate run today: `ktlintCheck`, `:app:detekt`, `:core:detekt`, `:app:testDebugUnitTest`, `:app:assembleDebug` (97.9 MB), `:app:assembleRelease` (31.5 MB, signed) — all PASSED |

---

## 3. What Was Added Since the Audit

### New capabilities (none existed at baseline)

1. **Knowledge Graph (Weeks 9–10)** — entity/relation/observation schema, `query_knowledge_graph` tool (all four modes), semantic search with hashing-based embeddings, 27 dedicated tests.
2. **Plugin System (Weeks 11–12)** — `PluginSystem` core API, `DefaultPluginRegistry` (reflection-based dynamic loading), built-in SmartHome/Health/Finance plugins, wired into DI.
3. **Device Maintenance Suite (Weeks 13–14)** — StorageJanitorTool, BatteryHealthTool, AppHibernationTool, PermissionAuditorTool, registered in `ToolRegistry` + `DefaultPluginRegistry`.
4. **Wear OS + Desktop Companion (Weeks 15–16)** — real transports (Play Services `MessageClient` DataLayer; OkHttp WebSocket with mutex-protected sends), 7-payload-type protocol, `PhoneCompanionGateway`, protocol + gateway tests.

### Test suite growth: 70 → 108 (all passing, 0 failures)

| Test file | Baseline | Current |
|---|---|---|
| RuleBasedLLMManagerTest | 25 | 25 |
| SummarizeUrlToolTest | 15 | 15 |
| SecretBoxTest | 9 | 9 |
| CronParserTest | 8 | 8 |
| MakeCallToolTest | 8 | 8 |
| ReadSmsToolTest | 5 | 5 |
| CompanionProtocolTest | — | 9 |
| KnowledgeGraphServiceTest | — | 10 |
| VectorMathTest | — | 10 |
| HashingEmbeddingModelTest | — | 7 |
| BuildConfigDebugTest | — | 2 |
| **Total** | **70** | **108** |

### Process/documentation discipline added

- `ISSUE_REGISTER.md` — 11 issues with severity, evidence, root cause, remediation, and verification status; deferred items carry written justification instead of silent drops.
- `PROGRESS.md` — per-milestone completion records with explicit classification of automated vs hardware-unverified scenarios.

---

## 4. What the Loop Caught That the Baseline Audit Missed

The baseline audit passed over the Weeks 9–10 "Knowledge Graph foundation" commit. A backwards audit in this loop found false completion:

- **KG-001 (High):** `cosineSimilarity()` returned a constant `0.0f` with a `// For now` comment — semantic search could never return a result while appearing to work.
- **KG-002 (High):** No `EmbeddingModel` implementation existed at all; DI supplied no model, so `mode=semantic` always returned "unavailable".
- **KG-004 (Medium):** Zero tests for the entire module.

Both were remediated (real vector math + functional hashing embeddings) and locked with 27 regression tests. A codebase-wide fake-success sweep followed; the only remaining placeholder is an **honest-failure** stub (see §5.2), and one plan-internal conflict was documented rather than silently "fixed" (PLAY-001: Play Feature Delivery vs GitHub/F-Droid distribution).

---

## 5. Still Open — Unchanged From the Baseline (not regressions, but not upgrades either)

1. **LLM inference is still `RuleBasedLLMManager`.** The baseline audit's biggest functional limitation stands. MediaPipe LLM integration exists only as a comment in `AgentModule.kt` ("swap for MediaPipeLLMManager when tasks are ready"). Gated on Plan.md Open Decision #2 (model choice) and on-device verification hardware.
2. **`get_location` is still a stub** — returns honest failure ("Location tool not fully implemented in prototype"). Same finding as the baseline audit; unchanged.
3. **Zero instrumented/device tests** (baseline R-2). All 108 tests are JVM unit tests. Wear OS DataLayer and desktop WebSocket communication are verified by protocol/structure tests only — real device-to-phone communication is **unverified**, labeled as such in PROGRESS.md, and requires a physical watch/desktop host.
4. **Performance 4/10 drivers unchanged** — no on-device model inference yet; same architectural posture as baseline.
5. **UX 5/10 unchanged** — no UI work in this period.

---

## 6. Bottom Line

- **Upgrade** on security, deployment, architecture, scope, and testing — the P1 credential exposure and both tracked-file problems the audit flagged as blockers are gone, verified in git today.
- The fake-success defect introduced during Phase 2 work (KG cosine stub) was caught by the loop's own audit within one milestone of introduction and remediated with regression coverage.
- The remaining gap to production readiness is concentrated in exactly two places the codebase cannot close alone: **model selection + on-device inference** (Plan.md Open Decision #2) and **hardware-verified device tests**. Both are documented with justification in `ISSUE_REGISTER.md` (KG-003, PLAY-001, and companion hardware items) — none are claimed complete.
