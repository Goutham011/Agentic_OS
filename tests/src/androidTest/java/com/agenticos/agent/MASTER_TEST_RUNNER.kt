package com.agenticos.agent

import org.junit.runner.RunWith
import org.junit.runners.Suite
import org.junit.runners.Suite.SuiteClasses

/**
 * MASTER TEST RUNNER - ALL FAILURE MODE TESTS
 * 
 * Run this single class to execute ALL tests in the entire test suite.
 * This catches every failure mode and edge case.
 * 
 * Usage:
 * ./gradlew connectedAndroidTest --tests "com.agenticos.agent.MASTER_TEST_RUNNER"
 * 
 * OR run all tests:
 * ./gradlew connectedAndroidTest
 * 
 * Test coverage includes:
 * - Database security and corruption
 * - Battery consumption limits
 * - Permission degradation handling
 * - Memory pressure scenarios
 * - Network failures and isolation
 * - Key rotation and encryption
 * - Concurrency and race conditions
 * - Resource exhaustion (memory, CPU, storage)
 * - Input validation (SQL injection, XSS, path traversal)
 * - Silent failure detection
 * - Security injection prevention
 * - Service lifecycle management
 * - Configuration changes
 * - Threading safety
 * - State persistence
 */
@RunWith(Suite::class)
@SuiteClasses(
    com.agenticos.agent.brutal.FailureModeTestSuite::class,
    AccessibilityServiceTest::class,
    AgentServiceBrutalTest::class,
    AlarmTimeEdgeCaseTest::class,
    AudioFocusLossTest::class,
    AutomationEngineTest::class,
    AutomationRaceConditionTest::class,
    BatteryDrain::class,
    BluetoothToggleTest::class,
    BroadcastReceiverTest::class,
    ConcurrencyTest::class,
    ConfigurationChangeTest::class,
    ContactListEdgeCaseTest::class,
    ContextEngineBrutalTest::class,
    ContextEngineFailureTest::class,
    DatabaseCorruptionTest::class,
    DatabaseSecurityTest::class,
    EncryptionKeyRotationTest::class,
    InputValidationTest::class,
    IntegrationRegressionTest::class,
    KeyRotationTest::class,
    KnowledgeGraphTest::class,
    LLMManagerBrutalTest::class,
    LLMParserEdgeCaseTest::class,
    LowMemoryTest::class,
    MediaIntelligenceTest::class,
    MediaPickerStressTest::class,
    MediaPlayerTest::class,
    MemoryPressureTest::class,
    NetworkFailureTest::class,
    NetworkIsolationTest::class,
    NetworkStateTest::class,
    OrientationTest::class,
    PermissionTest::class,
    PermissionDegradationTest::class,
    RaceConditionTest::class,
    ResourceExhaustionTest::class,
    ServiceCrashTest::class,
    SilentFailureTest::class,
    StateSurvivalTest::class,
    StorageCorruptionTest::class,
    ThreadingTest::class,
    ToolConcurrencyTest::class,
    ToolInjectionTest::class,
    ToolsBrutalTest::class,
    VoiceManagerBrutalTest::class,
    VoicePipelineFailureTest::class,
    VoicePipelineTest::class
)
class MASTER_TEST_RUNNER
