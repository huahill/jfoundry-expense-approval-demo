#!/usr/bin/env bash
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MAVEN_BIN="${DEMO_MAVEN_BIN:-mvn}"
TEST_ONLY=false
if [[ "${1:-}" == "--test-only" ]]; then
  TEST_ONLY=true
  shift
fi
cd "$PROJECT_ROOT"

if [[ "$TEST_ONLY" == false ]]; then
  "$MAVEN_BIN" "$@" -Pnative -DskipTests \
    -pl expense-approval-service,payment-processor-simulator -am clean package
fi

for application in expense-approval-service payment-processor-simulator; do
  if [[ ! -x "$PROJECT_ROOT/$application/target/$application" ]]; then
    echo "Missing native executable: $application. Build both applications before native acceptance." >&2
    exit 1
  fi
done

NATIVE_REPORT="$PROJECT_ROOT/end-to-end-tests/target/surefire-reports/TEST-io.github.xfoundries.demo.e2e.NativeExpenseApprovalMessagingEndToEndTest.xml"
rm -f "$NATIVE_REPORT"
"$MAVEN_BIN" "$@" -Pe2e verify

if [[ ! -f "$NATIVE_REPORT" ]] \
  || ! grep -Eq '<testsuite .*tests="[1-9][0-9]*"' "$NATIVE_REPORT" \
  || ! grep -Eq '<testsuite .*skipped="0"' "$NATIVE_REPORT"; then
  echo 'Native acceptance did not execute its test suite without skips.' >&2
  exit 1
fi

echo 'Native acceptance passed with no skipped native tests.'
