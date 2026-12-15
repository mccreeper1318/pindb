#!/bin/bash
# Run only on an ephemeral CI runner. Fixtures use the same bundle/package
# identity and native metadata as the release, not historical binary downloads.
set -euo pipefail
[[ "${CI:-}" == "true" && -n "${RUNNER_TEMP:-}" ]] || { echo "CI runner required"; exit 1; }
[[ "$(uname -m)" == arm64 ]] || { echo "Apple Silicon required"; exit 1; }
APP=/Applications/PinDB.app
ID=org.pindb.PinDB
[[ ! -e "$APP" ]] || { echo "Refusing to modify existing PinDB application"; exit 1; }
if pkgutil --pkg-info "$ID" >/dev/null 2>&1; then
  echo "Refusing to modify an existing PinDB receipt"; exit 1
fi
WORK="$(mktemp -d "$RUNNER_TEMP/pindb-pkg-smoke.XXXXXX")"
CANDIDATE="build/packages/PinDB-${CI_APP_VERSION}-macos-arm64.pkg"
mkdir -p "$WORK/artifact"
cp "$CANDIDATE" "$CANDIDATE.sha256" "$WORK/artifact/"
SETTINGS="$HOME/Library/Application Support/PinDB/installer-test-$$.properties"
DATABASE="$HOME/Documents/installer-test-$$.pindb"
cleanup() {
  local rc=$?
  trap - EXIT
  sudo rm -rf "$APP"
  sudo pkgutil --forget "$ID" >/dev/null 2>&1 || true
  rm -f "$SETTINGS" "$DATABASE"
  mkdir -p build/packages
  # Remove only synthetic PKGs from the dedicated build output.
  find build/packages -maxdepth 1 -type f \( -name '*.pkg' -o -name '*.pkg.sha256' \) -delete
  cp "$WORK/artifact/"* build/packages/
  rm -rf "$WORK"
  exit "$rc"
}
trap cleanup EXIT
mkdir -p "$(dirname "$SETTINGS")" "$(dirname "$DATABASE")"
printf 'theme=dark\n' > "$SETTINGS"
# Real SQLite file for the preservation check.
sqlite3 "$DATABASE" 'CREATE TABLE fixture (value TEXT); INSERT INTO fixture VALUES ("keep");'
shasum -a 256 "$SETTINGS" "$DATABASE" > "$WORK/fixtures.sha256"
versions=(0.5.0-beta.4 0.5.0-beta.4.test.1 0.5.0-beta.4.test.2 0.5.0-beta.5)
native=(1.5.0 2.0.1 2.0.2 2.10.0)
# Exercise the actual downloadable candidate as well as representative
# fixtures when testing within the Beta 5 allocation.
if [[ "$CI_APP_VERSION" =~ ^0\.5\.0-beta\.4\.test\.([0-9]+)$ ]] &&
   [[ "${BASH_REMATCH[1]}" -gt 2 ]]; then
  versions=(0.5.0-beta.4 0.5.0-beta.4.test.1 0.5.0-beta.4.test.2 "$CI_APP_VERSION" 0.5.0-beta.5)
  native=(1.5.0 2.0.1 2.0.2 "$CI_NATIVE_VERSION" 2.10.0)
fi
for i in "${!versions[@]}"; do
  VERSION="${versions[$i]}"
  EXPECTED="${native[$i]}"
  PKG="$WORK/PinDB-$VERSION-macos-arm64.pkg"
  if [[ "$VERSION" == "$CI_APP_VERSION" ]]; then
    cp "$WORK/artifact/PinDB-$VERSION-macos-arm64.pkg" "$PKG"
  else
    ./gradlew --no-daemon clean packageMacPkg "-PappVersion=$VERSION"
    cp "build/packages/PinDB-$VERSION-macos-arm64.pkg" "$PKG"
  fi
  bash packaging/macos/verify-package.sh "$PKG" arm64 "$ID" "$EXPECTED"
  sudo installer -pkg "$PKG" -target /
  [[ -x "$APP/Contents/MacOS/PinDB" ]]
  ACTUAL="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleVersion' "$APP/Contents/Info.plist")"
  [[ "$ACTUAL" == "$EXPECTED" ]] || { echo "Expected installed version $EXPECTED, got $ACTUAL"; exit 1; }
  [[ -n "$(find "$APP/Contents/app" -type f -name "pindb-$VERSION.jar" -print)" ]] ||
    { echo "Installed application is missing the expected PinDB JAR: $VERSION"; exit 1; }
  # Confirm the native Installer registered the same package identity.
  pkgutil --pkg-info "$ID"
  shasum -a 256 -c "$WORK/fixtures.sha256"
done
echo "Verified Apple Silicon fresh install, sequential test upgrades and official Beta 5 upgrade."
