#!/usr/bin/env bash
# Portable launcher for @@NAME@@: loads app.env, then starts the bundled runtime.

set -euo pipefail

APP_HOME="$(cd "$(dirname "$0")" && pwd)"
cd "$APP_HOME"

if [[ -f "$APP_HOME/app.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$APP_HOME/app.env"
  set +a
fi

# DYLD_LIBRARY_PATH crashes Chrome spawned by ChromeDriver on macOS
unset DYLD_LIBRARY_PATH

if command -v caffeinate >/dev/null 2>&1; then
  exec caffeinate -i "$APP_HOME/@@LAUNCH_PATH@@" "$@"
fi
exec "$APP_HOME/@@LAUNCH_PATH@@" "$@"
