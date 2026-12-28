#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="${1:-.}"
TARGET="${2:-debug-apk}"

cd "$PROJECT_DIR"
if [ ! -f build.gradle.kts ] && [ ! -f build.gradle ]; then
  echo "ERROR: Not a valid Gradle Android project." >&2
  exit 1
fi

case "$TARGET" in
  debug-apk)   TASK="assembleDebug" ;;
  release-apk) TASK="assembleRelease" ;;
  aab)         TASK="bundleRelease" ;;
  *)
    echo "ERROR: Unknown target '$TARGET' (use debug-apk, release-apk, or aab)" >&2
    exit 1
    ;;
esac

if [ -x ./gradlew ]; then
  ./gradlew "$TASK" --no-daemon --stacktrace
else
  gradle "$TASK" --no-daemon --stacktrace
fi
