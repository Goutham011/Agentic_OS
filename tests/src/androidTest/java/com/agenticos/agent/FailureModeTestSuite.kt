package com.agenticos.agent

import org.junit.runner.RunWith
import org.junit.runners.Suite
import org.junit.runners.Suite.SuiteClasses

/**
 * FAIL-SAFE TEST SUITE - Phase 0+1+2
 * 
 * This test suite brutally tests every known and potential failure mode
 * of the Agentic OS application. Each test is designed to catch edge cases
 * that cause crashes, security vulnerabilities, or undefined behavior.
 * 
 * Run this suite before ANY release:
 *   ./gradlew connectedAndroidTest
 * 
 * The suite is designed to FAIL FAST on any unexpected behavior.
 */
@RunWith(Suite::class)
@SuiteClasses(
    // Phase 0 - Core Infrastructure
    DatabaseSecurityTest::class,
    ToolInjectionTest::class,
    ToolConcurrencyTest::class,
    LLMParserEdgeCaseTest::class,
    ContextEngineFailureTest::class,
    VoicePipelineFailureTest::class,
    ServiceLifecycleTest::class,
    PermissionDegradationTest::class,
    MemoryPressureTest::class,
    InputValidationTest::class,
    NetworkIsolationTest::class,
    StorageCorruptionTest::class,
    EncryptionKeyRotationTest::class,
    AutomationRaceConditionTest::class,
    AccessibilityServiceTest::class,
    MediaPickerStressTest::class,
    ContactListEdgeCaseTest::class,
    AlarmTimeEdgeCaseTest::class,
    BluetoothToggleTest::class,
    
    // Phase 1 - Media Intelligence
    MediaIntelligenceTest::class,
    
    // Phase 2 - Knowledge Graph
    KnowledgeGraphTest::class,
    
    // Integration/Regression
    IntegrationRegressionTest::class
)
class FailureModeTestSuite
