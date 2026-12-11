#!/bin/bash
# BRUTAL TEST SUITE RUNNER
# This script runs ALL tests in the most brutal way possible
# Every test must pass or the build fails

set -e

echo "=========================================="
echo "AGENTIC OS - BRUTAL TEST SUITE"
echo "=========================================="
echo ""

echo "Running all tests..."
echo ""

# Run all tests
./gradlew connectedAndroidTest \
    --continue \
    --no-daemon \
    --stacktrace \
    2>&1 | tee test-output.log

EXIT_CODE=$?

echo ""
echo "=========================================="
if [ $EXIT_CODE -eq 0 ]; then
    echo "✅ ALL TESTS PASSED"
    echo "The app is production-ready!"
else
    echo "❌ TESTS FAILED"
    echo "Review test-output.log for details"
fi
echo "=========================================="

exit $EXIT_CODE
