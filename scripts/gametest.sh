#!/bin/sh
# Client gametest on the offline dev client (username Tester), in the hk-gametest docker image under xvfb.
# usage: scripts/gametest.sh <scenario> [guiScale]   scenarios: smoke
# Screenshots land in build/gametest/. QUICKCOMMANDS_ONLINE=1 drops --offline (first run, empty Gradle cache).
set -eu
MOD="$(cd "$(dirname "$0")/.." && pwd)"
cd "$MOD"
[ $# -ge 1 ] || { echo "usage: scripts/gametest.sh <scenario> [guiScale]" >&2; exit 2; }
SCENARIO="$1"
SCALE="${2:-2}"
OFFLINE=--offline
[ "${QUICKCOMMANDS_ONLINE:-}" = 1 ] && OFFLINE=
rm -rf build/run/clientGameTest/gametest build/run/clientGameTest/screenshots
mkdir -p build/gametest
flock /tmp/claude-1000/heavy.lock docker run --rm -m 3g --user "$(id -u):$(id -g)" -v "$MOD":/w -v /tmp/claude-1000/gh:/gh \
  -e GRADLE_USER_HOME=/gh -e HOME=/tmp -e LIBGL_ALWAYS_SOFTWARE=1 -e DISPLAY=:99 -w /w \
  --entrypoint sh hk-gametest:latest -c "Xvfb :99 -screen 0 1280x1024x24 -nolisten tcp & sleep 3; \
  ./gradlew runClientGameTest -Pscenario=$SCENARIO -PguiScale=$SCALE --console=plain $OFFLINE"
