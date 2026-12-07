#!/usr/bin/env bash
# Builds the Andy projects and their Docker images (linux/amd64, see README.md, step 9).
#
#   ./build.sh                          all projects with tests
#   ./build.sh andy-core frontend       only the given projects
#   ./build.sh --skip-tests [project…]  images only, e.g. on the server after git pull
#
# Backends need Java 25 or newer (and Docker for Testcontainers), the frontend tests need Node 24; the frontend images
# themselves are built in Docker. Images are tagged with the version of pom.xml (plus latest) or package.json.
set -euo pipefail

cd "$(dirname "$0")"

BACKENDS=(andy-core andy-task andy-alert andy-note andy-appointment andy-project andy-mail andy-kafka andy-graph andy andy-admin)
FRONTENDS=(frontend admin-frontend)
PROJECTS=("${BACKENDS[@]}" "${FRONTENDS[@]}")

usage() {
  echo "Usage: $0 [--skip-tests] [project ...]"
  echo "Projects: ${PROJECTS[*]}"
}

skip_tests=false
selected=()
for argument in "$@"; do
  case "$argument" in
    --skip-tests) skip_tests=true ;;
    -h | --help)
      usage
      exit 0
      ;;
    *)
      if [[ " ${PROJECTS[*]} " != *" $argument "* ]]; then
        echo "Unknown project: $argument" >&2
        usage >&2
        exit 1
      fi
      selected+=("$argument")
      ;;
  esac
done
if [[ ${#selected[@]} -eq 0 ]]; then
  selected=("${PROJECTS[@]}")
fi

if ! docker info > /dev/null 2>&1; then
  echo "Docker is not running; it is needed for the images and the tests." >&2
  exit 1
fi

build_backend() {
  local backend=$1
  if [[ "$skip_tests" == true ]]; then
    ./mvnw -B -pl "$backend" -am package jib:dockerBuild -DskipTests
  else
    # verify also checks the coverage of 100 %.
    ./mvnw -B -pl "$backend" -am verify jib:dockerBuild
  fi
}

# frontend -> andy-frontend, admin-frontend -> andy-admin-frontend; backends keep their name.
image_of() {
  case "$1" in
    frontend) echo andy-frontend ;;
    admin-frontend) echo andy-admin-frontend ;;
    *) echo "$1" ;;
  esac
}

build_frontend() {
  local frontend=$1 version
  version=$(sed -n 's/^  "version": "\(.*\)",$/\1/p' "$frontend/package.json")
  if [[ "$skip_tests" == false ]]; then
    (cd "$frontend" && npm ci && npm run lint && npm run coverage)
  fi
  docker build --platform linux/amd64 -t "$(image_of "$frontend"):$version" "$frontend"
}

built=()
for project in "${selected[@]}"; do
  echo "==> Building $project"
  if [[ " ${FRONTENDS[*]} " == *" $project "* ]]; then
    build_frontend "$project"
  else
    build_backend "$project"
  fi
  built+=("$project")
done

echo "==> Built: ${built[*]}"
images=()
for project in "${built[@]}"; do
  images+=("$(image_of "$project")")
done
docker images --format '{{.Repository}}:{{.Tag}}' | grep -E "^($(IFS='|'; echo "${images[*]}")):" | sort
