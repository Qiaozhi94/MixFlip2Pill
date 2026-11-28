#!/usr/bin/env bash
# 唯一的本地验证入口；CI 也只调用这个脚本。
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew --no-daemon -q :app:assembleDebug :app:testDebugUnitTest
echo "verify: OK"
