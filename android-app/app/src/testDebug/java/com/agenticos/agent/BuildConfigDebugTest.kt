package com.agenticos.agent

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEC-2 gate, debug variant: the build script defines `IS_DEBUG = true` for
 * debug builds so debug-only diagnostics remain visible on dev devices.
 * Lives in `src/testDebug` (debug-variant-only source set) so it is not
 * compiled into `testReleaseUnitTest`. The paired release test lives in
 * `src/testRelease` and asserts `IS_DEBUG = false`.
 */
class BuildConfigDebugTest {
    @Test
    fun debugVariantHasIsDebugEnabled() {
        assertTrue("Debug builds must report IS_DEBUG=true", BuildConfig.IS_DEBUG)
    }

    @Test
    fun isDebugAgreesWithPlatformFlag() {
        assertTrue("Platform DEBUG flag must be true for this variant", BuildConfig.DEBUG)
    }
}
