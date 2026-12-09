#!/usr/bin/env bash
# Starts the desktop application (local edition) from an earlier build of ./build-desktop.sh, without building anything.
#
#   ./start-desktop.sh                start the application (Electron window, needs a display)
#   ./start-desktop.sh --headless     start it without a display through xvfb-run (e.g. in a container), data in /tmp/andy
#
# Needs Java 25 or newer and Node.js 24 and the result of ./build-desktop.sh:
#   andy-local/target/andy-local-0.0.1-SNAPSHOT.jar + andy-local/target/services/, frontend/dist/, desktop/dist/ and desktop/node_modules/
set -euo pipefail

cd "$(dirname "$0")"

headless=false
for argument in "$@"; do
  case "$argument" in
    --headless) headless=true ;;
    -h | --help)
      sed -n '2,8p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "Unknown argument: $argument (see --help)" >&2
      exit 1
      ;;
  esac
done

missing=()
for path in andy-local/target/andy-local-0.0.1-SNAPSHOT.jar andy-local/target/services frontend/dist desktop/dist desktop/node_modules; do
  [[ -e "$path" ]] || missing+=("$path")
done
if [[ ${#missing[@]} -gt 0 ]]; then
  echo "Nothing to start: ${missing[*]} not found. Build first with ./build-desktop.sh" >&2
  exit 1
fi

java_command="${ANDY_JAVA:-${JAVA_HOME:+$JAVA_HOME/bin/java}}"
java_command="${java_command:-java}"
java_major="$("$java_command" -version 2>&1 | sed -n 's/.* version "\([0-9][0-9]*\).*/\1/p' | head -1)"
if [[ -z "$java_major" || "$java_major" -lt 25 ]]; then
  echo "Java 25 or newer is required (ANDY_JAVA, JAVA_HOME or the path), found: $("$java_command" -version 2>&1 | head -1)" >&2
  exit 1
fi
if [[ "$(node -p 'process.versions.node.split(".")[0]')" != "24" ]]; then
  echo "Node.js 24 is required, found: $(node -v)" >&2
  exit 1
fi

cd desktop
if [[ "$headless" == true ]]; then
  exec xvfb-run -a npx electron . --no-sandbox --user-data-dir=/tmp/andy
fi
exec npx electron .
