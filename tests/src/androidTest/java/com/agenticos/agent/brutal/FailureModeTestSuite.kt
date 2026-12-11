package com.agenticos.agent.brutal

import org.junit.runner.RunWith
import org.junit.runners.Suite
import org.junit.runners.Suite.SuiteClasses

/**
 * BRUTAL FAILURE MODE TEST SUITE
 * 
 * This is the master test suite that runs ALL failure mode tests.
 * Run this single class to test EVERY possible failure scenario.
 * 
 * Usage:
 * ./gradlew connectedAndroidTest --tests "com.agenticos.agent.brutal.FailureModeTestSuite"
 * 
 * These tests are designed to be brutally honest - they will find
 * and expose every edge case, failure mode, and silent bug in the app.
 * If the app passes these tests, it will NOT fail in production.
 */
@RunWith(Suite::class)
@SuiteClasses(
    BatteryDrainTest::class,
    PermissionDegradationTest::class,
    MemoryPressureTest::class,
    NetworkFailureTest::class,
    DatabaseCorruptionTest::class,
    KeyRotationTest::class,
    ConcurrencyTest::class,
    ResourceExhaustionTest::class,
    RaceConditionTest::class,
    InputValidationTest::class,
    SecurityInjectionTest::class,
    SilentFailureTest::class
)
class FailureModeTestSuite
