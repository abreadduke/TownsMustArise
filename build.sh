#!/bin/sh
set -eu
cd "$(dirname "$0")"

if [[ -n ${JAVA_HOME:-} ]]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi
if ! command -v javac >/dev/null || ! command -v jar >/dev/null; then
  echo 'JDK 21 or later is required. Set JAVA_HOME or add the JDK to your PATH' >&2
  exit 1
fi

mkdir -p build
classes=$(mktemp -d build/classes.XXXXXXXX)
trap 'rm -rf -- "$classes"' EXIT
javac --release 21 -proc:none -cp 'deps/*' -d "$classes" src/main/java/townsmustarise/*.java
jar cf build/TownsMustArise.jar -C "$classes" . -C src/main/resources .
