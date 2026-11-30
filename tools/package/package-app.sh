#!/usr/bin/env bash
# Usage: tools/package/package-app.sh (--jar <jar> | --profile <name>) [options]
# Builds a portable app folder (bundled JRE, no installer) from an executable jar with jpackage.
# Run on the target OS: jpackage only builds for the OS and CPU it runs on.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
BIN_DIR="${BIN_DIR:-$PROJECT_ROOT/tools/bin}"

DEFAULT_MODULES="java.xml java.logging java.sql java.desktop java.prefs java.scripting java.compiler java.security.jgss java.security.sasl jdk.unsupported java.naming java.management java.instrument java.net.http jdk.zipfs jdk.charsets jdk.localedata jdk.crypto.ec jdk.crypto.cryptoki"

log() { echo "[INFO] $*" >&2; }
warn() { echo "[WARN] $*" >&2; }
die() { echo "[ERROR] $*" >&2; exit 1; }

usage() {
  cat >&2 <<EOF
Usage: $(basename "$0") (--jar <path|name> | --profile <name>) [options]
  --profile <name>       Load tools/package/profiles/<name>.conf (CLI options override it)
  --jar <path|name>      Executable jar: a path, then tools/bin/<name>, then tools/bin/<name>.jar
  --build                Run mvn -pl <BUILD_MODULES> -am package -DskipTests first
  --name <name>          App name (default: jar name without version)
  --app-version <x.y.z>  Numeric version (default: from jar name; a leading 0 becomes 1)
  --main-class <class>   Override Main-Class (default: from MANIFEST.MF)
  --add-modules <list>   Extra JDK modules, comma separated
  --java-options <opt>   JVM option, repeatable
  --extra <src[:dest]>   Copy file/dir next to the app, repeatable
  --deps-from <glob>     Extra jars/zips scanned by jdeps (e.g. plugin zips), repeatable
  --env-template <file>  Template for app.env (default: .env.example)
  --env-default K=V      Override a key in app.env, repeatable
  --console              Windows-style console launcher (ignored on macOS/Linux)
  --icon <file>          App icon
  --out <dir>            Output root (default: tools/bin/portable)
  --keep-work            Keep the temp work dir
EOF
  exit 1
}

abs() { case "$1" in /*) echo "$1" ;; *) echo "$PROJECT_ROOT/$1" ;; esac; }

PROFILE="" JAR="" BUILD=false NAME="" APP_VERSION="" MAIN_CLASS="" ADD_MODULES="" ICON="" KEEP_WORK=false
BUILD_MODULES="" ENV_TEMPLATE="$PROJECT_ROOT/.env.example" OUT_ROOT="$BIN_DIR/portable" CONSOLE=false
JAVA_OPTIONS=() EXTRAS=() DEPS_FROM=() ENV_DEFAULTS=()

[[ $# -ge 1 ]] || usage

ARGS=("$@")
for ((i = 0; i < ${#ARGS[@]}; i++)); do
  if [[ "${ARGS[i]}" == "--profile" ]]; then
    PROFILE="${ARGS[i + 1]:-}"
  fi
done

if [[ -n "$PROFILE" ]]; then
  PROFILE_FILE="$SCRIPT_DIR/profiles/$PROFILE.conf"
  [[ -f "$PROFILE_FILE" ]] || die "Profile '$PROFILE' not found: $PROFILE_FILE"
  while IFS= read -r line || [[ -n "$line" ]]; do
    [[ -z "$line" || "$line" == \#* ]] && continue
    key="${line%%=*}"
    value="${line#*=}"
    case "$key" in
      JAR) JAR="$value" ;;
      NAME) NAME="$value" ;;
      BUILD_MODULES) BUILD_MODULES="$value" ;;
      MAIN_CLASS) MAIN_CLASS="$value" ;;
      ADD_MODULES) ADD_MODULES="$value" ;;
      CONSOLE) CONSOLE="$value" ;;
      EXTRA) IFS=';' read -ra parts <<<"$value"; EXTRAS+=("${parts[@]}") ;;
      DEPS_FROM) IFS=';' read -ra parts <<<"$value"; DEPS_FROM+=("${parts[@]}") ;;
      ENV_DEFAULTS) IFS=';' read -ra parts <<<"$value"; ENV_DEFAULTS+=("${parts[@]}") ;;
      JAVA_OPTIONS) IFS=';' read -ra parts <<<"$value"; JAVA_OPTIONS+=("${parts[@]}") ;;
      *) warn "Unknown profile key ignored: $key" ;;
    esac
  done <"$PROFILE_FILE"
fi

while [[ $# -gt 0 ]]; do
  case "$1" in
    --profile) shift 2 ;;
    --jar) JAR="${2:?}"; shift 2 ;;
    --build) BUILD=true; shift ;;
    --name) NAME="${2:?}"; shift 2 ;;
    --app-version) APP_VERSION="${2:?}"; shift 2 ;;
    --main-class) MAIN_CLASS="${2:?}"; shift 2 ;;
    --add-modules) ADD_MODULES="${2:?}"; shift 2 ;;
    --java-options) JAVA_OPTIONS+=("${2:?}"); shift 2 ;;
    --extra) EXTRAS+=("${2:?}"); shift 2 ;;
    --deps-from) DEPS_FROM+=("${2:?}"); shift 2 ;;
    --env-template) ENV_TEMPLATE="$(abs "${2:?}")"; shift 2 ;;
    --env-default) ENV_DEFAULTS+=("${2:?}"); shift 2 ;;
    --console) CONSOLE=true; shift ;; # Windows-only flag, accepted for parity
    --icon) ICON="$(abs "${2:?}")"; shift 2 ;;
    --out) OUT_ROOT="$(abs "${2:?}")"; shift 2 ;;
    --keep-work) KEEP_WORK=true; shift ;;
    -h | --help) usage ;;
    *) die "Unknown option: $1" ;;
  esac
done

[[ -n "$JAR" ]] || die "--jar or a profile with JAR is required"

for tool in jpackage jdeps java; do
  command -v "$tool" >/dev/null 2>&1 || die "'$tool' not found on PATH (a JDK 25+ is required)"
done
JDK_MAJOR="$(java -XshowSettings:properties -version 2>&1 | sed -n 's/.*java.specification.version = //p')"
[[ "${JDK_MAJOR:-0}" -ge 25 ]] || die "JDK 25+ is required, found: ${JDK_MAJOR:-unknown}"

if [[ "$BUILD" == true ]]; then
  [[ -n "$BUILD_MODULES" ]] || die "--build needs BUILD_MODULES from a profile"
  log "Building modules"
  (cd "$PROJECT_ROOT" && mvn -pl "$BUILD_MODULES" -am clean package -DskipTests)
fi

if [[ -f "$JAR" ]]; then
  JAR_PATH="$(cd "$(dirname "$JAR")" && pwd)/$(basename "$JAR")"
elif [[ -f "$PROJECT_ROOT/$JAR" ]]; then
  JAR_PATH="$PROJECT_ROOT/$JAR"
elif [[ -f "$BIN_DIR/$JAR" ]]; then
  JAR_PATH="$BIN_DIR/$JAR"
elif [[ -f "$BIN_DIR/$JAR.jar" ]]; then
  JAR_PATH="$BIN_DIR/$JAR.jar"
else
  die "Jar '$JAR' not found (looked in $PROJECT_ROOT and $BIN_DIR)"
fi

JAR_FILE="$(basename "$JAR_PATH" .jar)"
if [[ -z "$NAME" ]]; then
  NAME="$(echo "$JAR_FILE" | sed -E 's/-[0-9]+(\.[0-9]+)*(-SNAPSHOT)?(-all)?$//')"
fi

if [[ -z "$APP_VERSION" ]]; then
  raw="$(echo "$JAR_FILE" | sed -nE 's/.*-([0-9]+(\.[0-9]+)*)(-SNAPSHOT)?(-all)?$/\1/p')"
  APP_VERSION="${raw:-1.0.0}"
fi
IFS='.' read -r v_major v_minor v_patch _ <<<"$APP_VERSION"
[[ "${v_major:-0}" -ge 1 ]] || v_major=1
APP_VERSION="${v_major}.${v_minor:-0}.${v_patch:-0}"

case "$(uname -s)" in
  Darwin) OS_TAG=mac ;;
  Linux) OS_TAG=linux ;;
  *) die "Unsupported OS for this script: $(uname -s) (use package-app.ps1 on Windows)" ;;
esac

WORK="$(mktemp -d "${TMPDIR:-/tmp}/package-app.XXXXXX")"
cleanup() {
  if [[ "$KEEP_WORK" == true ]]; then log "Work dir kept: $WORK"; else rm -rf "$WORK"; fi
}
trap cleanup EXIT

INPUT="$WORK/input"
mkdir -p "$INPUT" "$WORK/image" "$WORK/scan"

MAIN_ENTRY="$(unzip -p "$JAR_PATH" META-INF/MANIFEST.MF | tr -d '\r' | sed -n 's/^Main-Class: *//p')"
CLASSPATH_SCAN=""
if [[ "$MAIN_ENTRY" == org.springframework.boot.loader.* ]]; then
  log "Spring Boot jar detected, extracting layers"
  java -Djarmode=tools -jar "$JAR_PATH" extract --destination "$INPUT" >&2
  MAIN_JAR="$(basename "$JAR_PATH")"
  [[ -f "$INPUT/$MAIN_JAR" ]] || die "Extraction did not produce $MAIN_JAR"
  MAIN_CLASS="${MAIN_CLASS:-$(unzip -p "$JAR_PATH" META-INF/MANIFEST.MF | tr -d '\r' | sed -n 's/^Start-Class: *//p')}"
  [[ -n "$MAIN_CLASS" ]] || die "Start-Class not found in manifest, pass --main-class"
  CLASSPATH_SCAN="$INPUT/lib/*"
else
  cp "$JAR_PATH" "$INPUT/"
  MAIN_JAR="$(basename "$JAR_PATH")"
  MAIN_CLASS="${MAIN_CLASS:-$MAIN_ENTRY}"
  [[ -n "$MAIN_CLASS" ]] || die "Main-Class not found in manifest, pass --main-class"
fi

log "App: $NAME $APP_VERSION | main: $MAIN_CLASS | jar: $MAIN_JAR"

JDEPS_ARGS=(--ignore-missing-deps --multi-release 25 --print-module-deps)
scan_modules() {
  jdeps "${JDEPS_ARGS[@]}" "$@" 2>/dev/null | tr ',' ' ' || true
}

MODULES="$(scan_modules ${CLASSPATH_SCAN:+--class-path "$CLASSPATH_SCAN"} "$INPUT/$MAIN_JAR")"

shopt -s nullglob
n=0
for pattern in ${DEPS_FROM[@]+"${DEPS_FROM[@]}"}; do
  for dep in $(abs "$pattern"); do
    n=$((n + 1))
    dir="$WORK/scan/$n"
    mkdir -p "$dir"
    case "$dep" in
      *.zip) unzip -q -o "$dep" -d "$dir" ;;
      *.jar) cp "$dep" "$dir/" ;;
    esac
    jars=()
    while IFS= read -r j; do jars+=("$j"); done < <(find "$dir" -name '*.jar')
    if [[ ${#jars[@]} -gt 0 ]]; then
      MODULES="$MODULES $(scan_modules --class-path "$dir/lib/*:$dir/*" "${jars[@]}")"
    fi
  done
done
shopt -u nullglob

AVAILABLE="$(java --list-modules | sed -E 's/@.*//')"
ALL="$MODULES $DEFAULT_MODULES ${ADD_MODULES//,/ }"
RESOLVED=""
for m in $(echo "$ALL" | tr ' ' '\n' | sort -u); do
  if grep -qx "$m" <<<"$AVAILABLE"; then
    RESOLVED="${RESOLVED:+$RESOLVED,}$m"
  fi
done
log "Modules: $RESOLVED"

JPACKAGE_ARGS=(
  --type app-image
  --name "$NAME"
  --app-version "$APP_VERSION"
  --dest "$WORK/image"
  --input "$INPUT"
  --main-jar "$MAIN_JAR"
  --main-class "$MAIN_CLASS"
  --add-modules "$RESOLVED"
  --jlink-options "--strip-debug --no-man-pages --no-header-files --compress zip-6"
  --java-options "-Dfile.encoding=UTF-8"
)
for opt in ${JAVA_OPTIONS[@]+"${JAVA_OPTIONS[@]}"}; do
  JPACKAGE_ARGS+=(--java-options "$opt")
done
[[ -n "$ICON" ]] && JPACKAGE_ARGS+=(--icon "$ICON")

log "Running jpackage"
jpackage "${JPACKAGE_ARGS[@]}" >&2

OUT_DIR="$OUT_ROOT/$NAME-$OS_TAG"
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

if [[ "$OS_TAG" == mac ]]; then
  APP_BUNDLE="$NAME.app"
  cp -R "$WORK/image/$APP_BUNDLE" "$OUT_DIR/"
  LAUNCH_PATH="$APP_BUNDLE/Contents/MacOS/$NAME"
else
  cp -R "$WORK/image/$NAME" "$OUT_DIR/"
  LAUNCH_PATH="$NAME/bin/$NAME"
fi

sed -e "s|@@LAUNCH_PATH@@|$LAUNCH_PATH|g" -e "s|@@NAME@@|$NAME|g" "$SCRIPT_DIR/launchers/run.sh" >"$OUT_DIR/run.sh"
chmod +x "$OUT_DIR/run.sh"

if [[ -f "$ENV_TEMPLATE" ]]; then
  cp "$ENV_TEMPLATE" "$OUT_DIR/app.env"
else
  warn "Env template not found, creating an empty app.env: $ENV_TEMPLATE"
  : >"$OUT_DIR/app.env"
fi
for kv in ${ENV_DEFAULTS[@]+"${ENV_DEFAULTS[@]}"}; do
  key="${kv%%=*}"
  if grep -qE "^#?${key}=" "$OUT_DIR/app.env"; then
    sed -i.bak -E "s|^#?${key}=.*|${kv//|/\\|}|" "$OUT_DIR/app.env"
    rm -f "$OUT_DIR/app.env.bak"
  else
    echo "$kv" >>"$OUT_DIR/app.env"
  fi
done

shopt -s nullglob
for spec in ${EXTRAS[@]+"${EXTRAS[@]}"}; do
  pattern="$(abs "${spec%%:*}")"
  dest="${spec#*:}"
  [[ "$spec" == *:* ]] || dest="$(basename "$pattern")"
  # shellcheck disable=SC2206
  matches=($pattern)
  [[ ${#matches[@]} -gt 0 ]] || { warn "Extra not found, skipped: $pattern"; continue; }
  mkdir -p "$OUT_DIR/$dest"
  cp -R "${matches[@]}" "$OUT_DIR/$dest/"
done
shopt -u nullglob

log "Done: $OUT_DIR ($(du -sh "$OUT_DIR" | cut -f1))"
echo "$OUT_DIR"
