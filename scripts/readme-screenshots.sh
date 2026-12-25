#!/usr/bin/env bash
# Track the render inputs and outputs together. Font rasterization can differ on macOS and Linux.
set -euo pipefail
cd "$(dirname "$0")/.."
tag=${2:?expected the release tag}
manifest=docs/images/screenshots.sha256

fingerprint() {
  echo "# $tag"
  shasum -a 256 docs/images/screen-{light,dark}.png \
    app/build.gradle.kts \
    app/src/main/java/io/github/takashyx/amassistantfix/MainActivity.kt \
    app/src/main/res/values/strings.xml \
    app/src/test/java/io/github/takashyx/amassistantfix/ReadmeScreenshotTest.kt
}

case "$1" in
  update)
    source_dir="app/build/readme/debug/${tag#v}"
    cp "$source_dir"/screen-{light,dark}.png docs/images/
    fingerprint > "$manifest"
    ;;
  check)
    if ! fingerprint | diff -u "$manifest" -; then
      echo "Run ./gradlew :app:updateReadmeScreenshots and include both PNGs and screenshots.sha256." >&2
      exit 1
    fi
    echo "OK: README screenshots match $tag"
    ;;
  *) echo "Usage: $0 update|check v<version>" >&2; exit 1 ;;
esac
