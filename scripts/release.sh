#!/usr/bin/env bash
# Local release helper: bumps the version, builds a signed APK, and prints the next command.
#
#   scripts/release.sh patch          # 0.1.0 -> 0.1.1
#   scripts/release.sh minor          # 0.1.0 -> 0.2.0
#   scripts/release.sh major          # 0.1.0 -> 1.0.0
#   scripts/release.sh custom 0.2.0-rc1
#
# Version numbers live only in git tags; this script reads the newest v* tag, works out the next
# SemVer, and hands VERSION_NAME/VERSION_CODE to Gradle exactly like the release workflow does.
# It does not commit anything: tagging and pushing is the last, deliberate step.
set -euo pipefail

BUMP="${1:-patch}"
CUSTOM="${2:-}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

need() { command -v "$1" >/dev/null 2>&1 || { echo "Missing required tool: $1" >&2; exit 1; }; }
need git
need keytool
[[ -x ./gradlew ]] || { echo "gradlew not found — run from the repository root." >&2; exit 1; }

if [[ -n "${TUMPUK_KEYSTORE:-}" && -n "${TUMPUK_KEYSTORE_PASSWORD:-}" ]]; then
  echo "Using keystore: $TUMPUK_KEYSTORE"
else
  echo "::warning TUMPUK_KEYSTORE / TUMPUK_KEYSTORE_PASSWORD are not set; the release build will refuse to run."
  echo "  See androidApp/KEYSTORE.md for how to create one."
fi

LATEST="$(git tag -l 'v*.*.*' | sort -V -r | head -n 1)"
[[ -z "$LATEST" ]] && LATEST="v0.0.0"
CLEAN="${LATEST#v}"
CORE="${CLEAN%%-*}"
IFS='.' read -r MAJOR MINOR PATCH <<< "$CORE"
MAJOR="${MAJOR:-0}"; MINOR="${MINOR:-0}"; PATCH="${PATCH:-0}"

case "$BUMP" in
  patch) PATCH=$((PATCH + 1)); VERSION="${MAJOR}.${MINOR}.${PATCH}" ;;
  minor) MINOR=$((MINOR + 1)); PATCH=0; VERSION="${MAJOR}.${MINOR}.${PATCH}" ;;
  major) MAJOR=$((MAJOR + 1)); MINOR=0; PATCH=0; VERSION="${MAJOR}.${MINOR}.${PATCH}" ;;
  custom)
    if [[ ! "$CUSTOM" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ ]]; then
      echo "custom version must look like 1.2.3 or 1.2.3-rc1 (got '$CUSTOM')" >&2
      exit 1
    fi
    VERSION="${CUSTOM#v}"
    ;;
  *) echo "usage: $0 {patch|minor|major|custom <version>}" >&2; exit 1 ;;
esac

CORE="${VERSION%%-*}"
IFS='.' read -r V_MAJOR V_MINOR V_PATCH <<< "$CORE"
VERSION_CODE=$(( V_MAJOR * 1000000 + V_MINOR * 1000 + V_PATCH ))
TAG="v${VERSION}"

echo "Latest tag : $LATEST"
echo "Next       : $VERSION (code $VERSION_CODE, tag $TAG)"

# Refuse to reuse an existing tag: Android would treat two different builds as the same release.
if git rev-parse "$TAG" >/dev/null 2>&1; then
  echo "Tag $TAG already exists. Pick another version." >&2
  exit 1
fi

echo
echo "Running tests and building the release APK..."
VERSION_NAME="$VERSION" VERSION_CODE="$VERSION_CODE" ./gradlew :core:jvmTest :androidApp:assembleRelease "$@"

APK="$(find androidApp/build/outputs/apk/release -maxdepth 1 -name '*.apk' | head -1)"
mkdir -p dist
cp "$APK" "dist/Tumpuk-${VERSION}.apk"
echo
echo "APK: dist/Tumpuk-${VERSION}.apk"
echo
echo "Next steps (tagging is deliberately manual):"
echo "  git tag -a $TAG -m \"Tumpuk $VERSION\" && git push origin $TAG"
echo "  # or let the GitHub workflow do it: Actions → Release → Run workflow (custom $VERSION)"
