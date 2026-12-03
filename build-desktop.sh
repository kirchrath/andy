#!/usr/bin/env bash
# Builds the complete desktop application (local edition): the services with andy-local, the user interface and the Electron shell.
#
#   ./build-desktop.sh                build everything with the tests of the Java modules
#   ./build-desktop.sh --skip-tests   build without running the tests
#   ./build-desktop.sh --start        start the application after the build (Electron window, needs a display)
#
# Needs Java 25 or newer (and Docker for the Testcontainers of the tests) and Node.js 24. The result stays in the project folders:
#   andy-local/target/andy-local-0.0.1-SNAPSHOT.jar + andy-local/target/services/   the services in one program
#   frontend/dist/                                                                  the user interface (mode "localedition")
#   desktop/dist/                                                                   the Electron shell
# An installer is not built yet (stage 5 in LOCAL.md); `npm start` in desktop/ runs the shell from these folders.
set -euo pipefail

cd "$(dirname "$0")"

skip_tests=false
start=false
for argument in "$@"; do
  case "$argument" in
    --skip-tests) skip_tests=true ;;
    --start) start=true ;;
    -h | --help)
      sed -n '2,12p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "Unknown argument: $argument (see --help)" >&2
      exit 1
      ;;
  esac
done

# The versions the projects require: Java 25 or newer (pom.xml compiles for Java 25), Node.js 24 (frontend/package.json and
# desktop/package.json).
java_major="$(java -version 2>&1 | sed -n 's/.* version "\([0-9][0-9]*\).*/\1/p' | head -1)"
if [[ -z "$java_major" || "$java_major" -lt 25 ]]; then
  echo "Java 25 or newer is required (JAVA_HOME or the path), found: $(java -version 2>&1 | head -1)" >&2
  exit 1
fi
if [[ "$(node -p 'process.versions.node.split(".")[0]')" != "24" ]]; then
  echo "Node.js 24 is required, found: $(node -v)" >&2
  exit 1
fi

echo "==> Services and andy-local (Maven)"
maven_goal=verify
maven_options=()
if [[ "$skip_tests" == true ]]; then
  maven_goal=package
  maven_options=(-DskipTests)
fi
# ${array[@]+…}: an empty array is "unbound" with set -u in bash 3.2 (macOS)
./mvnw -B -pl andy-local -am "$maven_goal" ${maven_options[@]+"${maven_options[@]}"}

echo "==> User interface (mode localedition)"
(
  cd frontend
  npm ci
  if [[ "$skip_tests" == false ]]; then
    npm test
  fi
  npm run build -- --mode localedition
)

echo "==> Electron shell"
(
  cd desktop
  npm ci
  if [[ "$skip_tests" == false ]]; then
    npm test
  fi
  npm run build
)

echo "==> Done: the desktop application is built."
if [[ "$start" == true ]]; then
  echo "==> Starting the application"
  (cd desktop && npm run brand && npx electron .)
else
  echo "    Start it with: ./build-desktop.sh --start   (or: cd desktop && npm start)"
fi
