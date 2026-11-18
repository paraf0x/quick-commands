#!/bin/sh
# Build and unit tests in the hk-gametest docker image. usage: scripts/build.sh [gradle args, default: build]
# QUICKCOMMANDS_ONLINE=1 drops --offline (first run, empty Gradle cache).
set -eu
MOD="$(cd "$(dirname "$0")/.." && pwd)"
cd "$MOD"
[ $# -eq 0 ] && set -- build
OFFLINE=--offline
[ "${QUICKCOMMANDS_ONLINE:-}" = 1 ] && OFFLINE=
flock /tmp/claude-1000/heavy.lock docker run --rm -m 3g --user "$(id -u):$(id -g)" \
  -v "$MOD":/w -v /tmp/claude-1000/gh:/gh -e GRADLE_USER_HOME=/gh -e HOME=/tmp -w /w \
  --entrypoint sh hk-gametest:latest -c './gradlew "$@" --console=plain '"$OFFLINE" sh "$@"
