#!/usr/bin/env bash
set -euo pipefail

export DISPLAY="${DISPLAY:-:99}"
DISP_NUM="${DISPLAY#:}"

# Remove stale X11 lock files left over from a previous (crashed) run
rm -f "/tmp/.X${DISP_NUM}-lock" "/tmp/.X11-unix/X${DISP_NUM}" 2>/dev/null || true

Xvfb "$DISPLAY" -screen 0 1280x720x24 -nolisten tcp -ac &
echo "[test-runner] Xvfb started on $DISPLAY"

exec java -jar /app/app.jar
