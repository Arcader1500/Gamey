#!/usr/bin/env bash
set -euo pipefail

TAG="${1:-$(git describe --tags --exact-match 2>/dev/null || echo 'v1.0.0')}"
APK_PATH="${2:-}"
OUT_PATH="${3:-dist/RELEASE_NOTES.md}"
SIGNED_MODE="${4:-debug-fallback}"

mkdir -p "$(dirname "$OUT_PATH")"

PREV_TAG=$(git describe --tags --abbrev=0 "${TAG}^" 2>/dev/null || true)

if [ -n "$PREV_TAG" ]; then
  RANGE="${PREV_TAG}..${TAG}"
  COMPARE_LABEL="Changes since \`${PREV_TAG}\`"
else
  RANGE="HEAD"
  COMPARE_LABEL="Initial Release Changes"
fi

SHA256=""
APK_NAME=""
APK_SIZE=""
if [ -n "$APK_PATH" ] && [ -f "$APK_PATH" ]; then
  APK_NAME=$(basename "$APK_PATH")
  SHA256=$(sha256sum "$APK_PATH" | awk '{print $1}')
  APK_SIZE=$(du -h "$APK_PATH" | awk '{print $1}')
fi

{
  echo "# Gamey ${TAG}"
  echo ""
  echo "100% offline Android mini-games collection (zero network permissions)."
  echo ""
  echo "## Download & Install"
  echo ""
  if [ -n "$APK_NAME" ]; then
    echo "- **APK:** \`${APK_NAME}\` (${APK_SIZE})"
    echo "- **SHA-256:** \`${SHA256}\`"
  fi
  if [ "$SIGNED_MODE" = "release" ]; then
    echo "- **Signing:** Release keystore"
  else
    echo "- **Signing:** Debug fallback keystore (sideloadable; configure \`KEYSTORE_BASE64\` secrets for production signing)"
  fi
  echo "- **Requirements:** Android 7.0+ (API 24+)"
  echo ""
  echo "1. Download the \`.apk\` file from the **Assets** section below."
  echo "2. Open it on your Android device (allow installing from unknown sources if prompted)."
  echo ""
  echo "## ${COMPARE_LABEL}"
  echo ""
  git log "$RANGE" --pretty=format:"- %s (%h)" --no-merges || echo "- Release build"
  echo ""
} > "$OUT_PATH"

echo "Generated release notes at ${OUT_PATH}"
