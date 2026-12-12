package com.agenticos.agent

import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * SEC-2 acceptance test (release variant): the build script defines
 * `IS_DEBUG = false` for release builds so R8 strips debug-only
 * diagnostics entirely. Verified via `./gradlew :app:testReleaseUnitTest`.
 */
class BuildConfigReleaseTest {
    @Test
    fun releaseVariantHasIsDebugDisabled() {
        assertFalse("Release builds must report IS_DEBUG=false", BuildConfig.IS_DEBUG)
    }

    @Test
    fun isDebugAgreesWithPlatformFlag() {
        assertFalse("Platform DEBUG flag must be false for release", BuildConfig.DEBUG)
    }
}
