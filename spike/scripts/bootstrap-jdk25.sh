#!/usr/bin/env bash
# Pins the JVM used by the java25-e2e behavior lane (issue #164): the lane
# compiles AND RUNS real Java 25 fixtures (instance main methods, compact
# source files), so it must run under a digest-verified Temurin 25.0.5.1+2.
# Issue #230: the pin is measurement-relevant now — adapter-coverage arms
# the java25 lane in a second invocation under this JDK, whose JaCoCo
# session joins the coverage denominator (append-merged with the 17-pinned
# sessions; target/classes are compiled under 17 and guarded by digest).
# make java-lint itself stays pinned to Temurin 17.0.21.1; PMD numbers
# are never taken under 25. Prints the JDK home directory (JAVA_HOME) on
# stdout.
#
# Usage:
#   bootstrap-jdk25.sh                 resolve (download + verify) the pinned JDK
#   bootstrap-jdk25.sh --verify-home D verify that D is the pinned JDK (JDK25_BOOTSTRAP)
set -euo pipefail

JDK25_JAVA_VERSION="25.0.5.1"
JDK25_BUILD="2"
JDK25_TAG="jdk-${JDK25_JAVA_VERSION}+${JDK25_BUILD}"
CACHE_ROOT="${SPIKE_CACHE_DIR:-${XDG_CACHE_HOME:-$HOME/.cache}/project-lightpath}"
INSTALL_ROOT="$CACHE_ROOT/$JDK25_TAG"
BASE_URL="https://github.com/adoptium/temurin25-binaries/releases/download/${JDK25_TAG}"

java_home() {
  local home="$1"
  if [[ "$(uname -s)" == "Darwin" && -x "$home/Contents/Home/bin/java" ]]; then
    printf '%s\n' "$home/Contents/Home"
  else
    printf '%s\n' "$home"
  fi
}

# A valid install must report the pinned java.version AND the exact Temurin
# vendor token with build (java -version writes to stderr — redirect and
# fail on a nonzero probe exit), so a same-version foreign JVM cannot
# satisfy the pin and a different build number (+3 vs +2) does not
# prefix-match.
jdk_reports_pinned_version() {
  local java_bin output
  java_bin="$(java_home "$1")/bin/java"
  [[ -x "$java_bin" ]] || return 1
  output="$("$java_bin" -version 2>&1)" || return 1
  printf '%s' "$output" | grep -F "openjdk version \"$JDK25_JAVA_VERSION\"" >/dev/null \
    && printf '%s' "$output" | grep -F "Temurin-${JDK25_JAVA_VERSION}+${JDK25_BUILD} " >/dev/null
}

jdk_verified() {
  local home
  home="$(java_home "$1")"
  [[ -x "$home/bin/java" ]] && jdk_reports_pinned_version "$1"
}

# Supplied-home verification runs BEFORE platform selection so the
# JDK25_BOOTSTRAP recovery path also works on platforms this script cannot
# download for.
if [[ "${1:-}" == "--verify-home" ]]; then
  if [[ $# -ne 2 || ! -d "$2" ]]; then
    echo "usage: bootstrap-jdk25.sh --verify-home <jdk-home>" >&2
    exit 2
  fi
  if ! jdk_verified "$2"; then
    echo "bootstrap-jdk25: JDK25_BOOTSTRAP home $2 does not report the pinned Temurin" \
      "$JDK25_JAVA_VERSION; the java25-e2e behavior lane requires the pinned JDK" >&2
    exit 1
  fi
  printf '%s\n' "$(java_home "$2")"
  exit 0
fi

# Keep the default distribution independently authenticated. Repinning the JDK
# means editing this case block's digests in the same reviewed change; a stale
# digest fails closed at download time.
case "$(uname -s):$(uname -m)" in
  Darwin:arm64)
    JDK25_PLATFORM="aarch64_mac"
    EXPECTED_SHA256="248353ea41be39d5d2c1c67c7ce0ae4d1668966aacd0c5308464bc1be42f677b"
    ;;
  Darwin:x86_64)
    JDK25_PLATFORM="x64_mac"
    EXPECTED_SHA256="b4b96fb7b9babd1b4faab1238e1835d0d7dd77b0690d220643c749a9ac00db36"
    ;;
  Linux:x86_64)
    JDK25_PLATFORM="x64_linux"
    EXPECTED_SHA256="760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0"
    ;;
  Linux:aarch64)
    JDK25_PLATFORM="aarch64_linux"
    EXPECTED_SHA256="c37879e0d08eeb1baa69fcbb7758cd455b7b1c0ceab1e2a136ccb1713c530984"
    ;;
  *)
    echo "bootstrap-jdk25: unsupported platform $(uname -s)/$(uname -m); the java25-e2e" \
      "lane requires Temurin ${JDK25_JAVA_VERSION} — install it and pass JDK25_BOOTSTRAP=<home>" >&2
    exit 1
    ;;
esac
if [[ "$JDK25_JAVA_VERSION" != "25.0.5.1" ]]; then
  echo "bootstrap-jdk25: JDK25_JAVA_VERSION was edited without updating the pinned digests; refusing to run" >&2
  exit 1
fi
EXPECTED_SHA256="$(printf '%s' "$EXPECTED_SHA256" | tr -d '[:space:]' | tr '[:upper:]' '[:lower:]')"

ARCHIVE="$CACHE_ROOT/OpenJDK25U-jdk_${JDK25_PLATFORM}_hotspot_${JDK25_JAVA_VERSION}_${JDK25_BUILD}.tar.gz"
ARCHIVE_URL="$BASE_URL/OpenJDK25U-jdk_${JDK25_PLATFORM}_hotspot_${JDK25_JAVA_VERSION}_${JDK25_BUILD}.tar.gz"

archive_digest() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$1" | awk '{print $1}'
  else
    shasum -a 256 "$1" | awk '{print $1}'
  fi
}

mkdir -p "$CACHE_ROOT"
LOCK_DIR="$CACHE_ROOT/$JDK25_TAG.lock"
LOCK_WAIT_SECONDS="${JDK25_LOCK_TIMEOUT_SECONDS:-120}"
if ! [[ "$LOCK_WAIT_SECONDS" =~ ^[0-9]+$ ]]; then
  echo "JDK25_LOCK_TIMEOUT_SECONDS must be a non-negative integer: $LOCK_WAIT_SECONDS" >&2
  exit 1
fi
# Normalize to base-10 ONCE: a value like 08 is invalid octal and would make
# every later arithmetic comparison error (silently skipping the timeout
# exit) even though the regex above accepts it.
LOCK_WAIT_SECONDS=$((10#$LOCK_WAIT_SECONDS))
LOCK_ACQUIRED=false
PENDING_SIGNAL=""
PENDING_STATUS=0
EXTRACTING=false
PARTIAL_FILE=""
handle_signal() {
  PENDING_SIGNAL="$1"
  PENDING_STATUS="$2"
  if [[ "$LOCK_ACQUIRED" == true ]]; then
    exit "$PENDING_STATUS"
  fi
}
release_lock() {
  if [[ "$LOCK_ACQUIRED" == true ]]; then
    rmdir "$LOCK_DIR" 2>/dev/null || true
    LOCK_ACQUIRED=false
  fi
}
cleanup() {
  if [[ "$EXTRACTING" == true ]]; then
    rm -rf "$INSTALL_ROOT" || true
  fi
  if [[ -n "$PARTIAL_FILE" ]]; then
    rm -f "$PARTIAL_FILE" || true
  fi
  release_lock
}
trap cleanup EXIT
trap 'handle_signal INT 130' INT
trap 'handle_signal TERM 143' TERM

LOCK_WAITED=0
while ! mkdir "$LOCK_DIR" 2>/dev/null; do
  if [[ -n "$PENDING_SIGNAL" ]]; then
    exit "$PENDING_STATUS"
  fi
  if (( LOCK_WAITED >= LOCK_WAIT_SECONDS )); then
    echo "timed out waiting for JDK cache lock: $LOCK_DIR; remove it and retry only after confirming no bootstrap process is using it" >&2
    exit 1
  fi
  sleep 1
  LOCK_WAITED=$((LOCK_WAITED + 1))
done
LOCK_ACQUIRED=true
if [[ -n "$PENDING_SIGNAL" ]]; then
  exit "$PENDING_STATUS"
fi

if [[ -d "$INSTALL_ROOT" ]] && jdk_verified "$INSTALL_ROOT"; then
  java_home "$INSTALL_ROOT"
  exit 0
fi
rm -rf "$INSTALL_ROOT"
if [[ -f "$ARCHIVE" ]] && [[ "$(archive_digest "$ARCHIVE")" != "$EXPECTED_SHA256" ]]; then
  rm -f "$ARCHIVE"
fi
if [[ ! -f "$ARCHIVE" ]]; then
  PARTIAL_FILE="$ARCHIVE.part.$$"
  if ! curl --fail --location --silent --show-error \
      --proto '=https' --proto-redir '=https' \
      --retry 4 --retry-all-errors --retry-delay 2 \
      --connect-timeout 20 --max-time 600 \
      "$ARCHIVE_URL" --output "$PARTIAL_FILE"; then
    rm -f "$PARTIAL_FILE"
    PARTIAL_FILE=""
    echo "unable to download Temurin $JDK25_TAG for $JDK25_PLATFORM" >&2
    exit 1
  fi
  if [[ "$(archive_digest "$PARTIAL_FILE")" != "$EXPECTED_SHA256" ]]; then
    rm -f "$PARTIAL_FILE"
    PARTIAL_FILE=""
    echo "downloaded Temurin $JDK25_TAG archive failed SHA-256 verification" >&2
    exit 1
  fi
  mv "$PARTIAL_FILE" "$ARCHIVE"
  PARTIAL_FILE=""
fi
EXTRACTING=true
tar -xzf "$ARCHIVE" -C "$CACHE_ROOT"
EXTRACTING=false
if ! jdk_verified "$INSTALL_ROOT"; then
  rm -rf "$INSTALL_ROOT"
  echo "authenticated Temurin $JDK25_TAG archive did not produce a JDK reporting $JDK25_JAVA_VERSION" >&2
  exit 1
fi

java_home "$INSTALL_ROOT"
