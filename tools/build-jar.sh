#!/usr/bin/env bash
# Usage: tools/build-jar.sh [-l] <module-name|module/path> [mvn args...]
# Builds the executable jar of a module and copies it to tools/bin, where run-jar.sh looks it up.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
BIN_DIR="${BIN_DIR:-$SCRIPT_DIR/bin}"
# a relative BIN_DIR must keep meaning the caller's folder after the cd below
[[ "$BIN_DIR" == /* ]] || BIN_DIR="$PWD/$BIN_DIR"
ENV_FILE="${ENV_FILE:-$PROJECT_ROOT/dev.env}"
[[ "$ENV_FILE" == /* ]] || ENV_FILE="$PWD/$ENV_FILE"
CALLER_DIR="$PWD"

DEV_DESK_APP=modules/tool/tool-dev-desk/tool-dev-desk-app
DEV_DESK_PLUGINS=modules/tool/tool-dev-desk/tool-dev-desk-plugins
DEV_DESK_DIST=modules/tool/tool-dev-desk/dist/plugins

list_modules() {
  echo "Modules with an executable jar:" >&2
  (cd "$PROJECT_ROOT" &&
    find modules/tool/tool-core modules/tool/tool-dev-desk -name pom.xml -not -path '*/target/*' \
      -exec grep -l -E 'maven-shade-plugin|spring-boot-maven-plugin' {} +) |
    while read -r pom; do basename "$(dirname "$pom")"; done | sort | sed 's/^/  /' >&2
}

# same folder the app scans: DEV_DESK_PLUGINS_DIR, resolved the way the app resolves it
plugins_dir() {
  local dir="${DEV_DESK_PLUGINS_DIR:-}"
  if [[ -f "$ENV_FILE" ]]; then
    # subshell: the secrets of the env file must not leak into the build
    dir="$(
      set -a
      # shellcheck disable=SC1090
      source "$ENV_FILE" >/dev/null
      printf '%s' "${DEV_DESK_PLUGINS_DIR:-}"
    )"
  fi
  [[ -n "$dir" ]] || dir="$BIN_DIR/plugins"
  [[ "$dir" != "~/"* ]] || dir="$HOME/${dir#??}"
  [[ "$dir" == /* ]] || dir="$CALLER_DIR/$dir"
  printf '%s' "$dir"
}

usage() {
  echo "Usage: $(basename "$0") [-l] <module-name|module/path> [mvn args...]" >&2
  echo "       BIN_DIR=path/to/dir  overrides the output folder (default: $BIN_DIR)" >&2
  echo "       ENV_FILE=path/to/env  gives DEV_DESK_PLUGINS_DIR (default: $ENV_FILE)" >&2
  list_modules
  exit 1
}

[[ $# -ge 1 ]] || usage
if [[ "$1" == "-l" || "$1" == "--list" ]]; then
  list_modules
  exit 0
fi

MODULE_ARG="${1%/}"
shift

cd "$PROJECT_ROOT"

MODULE=""
if [[ -n "$MODULE_ARG" && -f "$MODULE_ARG/pom.xml" ]]; then
  MODULE="$MODULE_ARG"
elif [[ -n "$MODULE_ARG" && "$MODULE_ARG" != */* ]]; then
  POM="$(find modules -path "*/$MODULE_ARG/pom.xml" -not -path '*/target/*' | head -n 1)"
  [[ -z "$POM" ]] || MODULE="$(dirname "$POM")"
fi

if [[ -z "$MODULE" ]]; then
  echo "[ERROR] Module '$MODULE_ARG' not found" >&2
  list_modules
  exit 1
fi

PROJECTS="$MODULE"
if [[ "$MODULE" == "$DEV_DESK_APP" ]]; then
  for plugin in "$DEV_DESK_PLUGINS"/plugin-*; do
    [[ ! -f "$plugin/pom.xml" ]] || PROJECTS="$PROJECTS,$plugin"
  done
fi

echo "[INFO] building: $MODULE" >&2
mvn -pl "$PROJECTS" -am clean package -DskipTests "$@"

shopt -s nullglob
JARS=("$MODULE"/target/*-all.jar)
[[ ${#JARS[@]} -gt 0 ]] || JARS=("$MODULE"/target/*.jar)
if [[ ${#JARS[@]} -eq 0 ]]; then
  echo "[ERROR] No jar found in $MODULE/target" >&2
  exit 1
fi

mkdir -p "$BIN_DIR"
cp "${JARS[@]}" "$BIN_DIR/"

if [[ "$MODULE" == "$DEV_DESK_APP" ]]; then
  PLUGINS_DIR="$(plugins_dir)"
  mkdir -p "$PLUGINS_DIR"
  # the env file may point at the build output itself, where cp would fail
  if [[ "$PLUGINS_DIR" -ef "$DEV_DESK_DIST" ]]; then
    echo "[INFO] plugins already in $PLUGINS_DIR" >&2
  else
    cp "$DEV_DESK_DIST"/*.zip "$PLUGINS_DIR/"
    echo "[INFO] plugins copied to $PLUGINS_DIR" >&2
  fi
fi

for jar in "${JARS[@]}"; do
  echo "[INFO] copied: $BIN_DIR/$(basename "$jar")" >&2
  echo "[INFO] run:    tools/run-jar.sh $(basename "$jar" .jar)" >&2
done
