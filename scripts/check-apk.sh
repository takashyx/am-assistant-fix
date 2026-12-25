#!/usr/bin/env bash
# Checks a built APK against what the README promises.
# Usage: scripts/check-apk.sh <apk> [tag]
set -euo pipefail

apk=$1
tag=${2:-}
sdk=${ANDROID_HOME:?ANDROID_HOME must be set}
tools=$(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)

# Read the merged manifest from the APK itself, so permissions added by libraries are caught too.
dump=$("$tools/aapt2" dump permissions "$apk")
permissions=$(grep -v '^package:' <<<"$dump" || true)
if [[ -n $permissions ]]; then
  echo "The APK must not request or define any permission, but it contains:" >&2
  echo "$permissions" >&2
  exit 1
fi
echo "OK: no permissions"

badging=$("$tools/aapt2" dump badging "$apk")
version=$(sed -n "s/^package:.* versionName='\([^']*\)'.*/\1/p" <<<"$badging")
echo "versionName: $version"
if [[ -n $tag && $tag != "v$version" ]]; then
  echo "Tag $tag does not match versionName $version (expected v$version)" >&2
  exit 1
fi

if [[ -n $tag ]]; then
  bash "$(dirname "$0")/readme-screenshots.sh" check "$tag"
fi
