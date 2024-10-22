#!/usr/bin/env bash
# Builds and runs the app. Requires JDK 17+ and JavaFX, found in this order:
#   PATH_TO_FX, a javafx-sdk-* folder in ~, ~/Downloads or /opt, a JDK with JavaFX
#   built in, or the Debian/Ubuntu openjfx package.
#
# PM_VAULT=/path/to/vault.dat   use a different vault file
# JAVA_OPTS=...                 extra JVM options, e.g. -Dglass.gtk.uiScale=2
set -euo pipefail

if [[ -n "${PATH_TO_FX:-}" && -d "$PATH_TO_FX" ]]; then PATH_TO_FX="$(cd "$PATH_TO_FX" && pwd)"; fi

cd "$(dirname "$0")"

if ! command -v javac >/dev/null; then
  echo "javac not found: install a JDK 17+ (e.g. openjdk-21-jdk / java-21-openjdk-devel / jdk21-openjdk)." >&2
  exit 1
fi

find_fx() {
  local base d
  for base in "$HOME" "$HOME/Downloads" /opt; do
    for d in $(ls -d "$base"/javafx-sdk-*/lib 2>/dev/null | sort -rV); do
      if [[ -f "$d/javafx.controls.jar" ]]; then echo "$d"; return; fi
    done
  done
  if [[ -f /usr/share/openjfx/lib/javafx.controls.jar ]]; then echo /usr/share/openjfx/lib; fi
}

FX_PATH=()
RUN_PATH=out
if [[ -z "${PATH_TO_FX:-}" ]] && java --list-modules 2>/dev/null | grep -q '^javafx\.controls@'; then
  echo "Using the JavaFX built into this JDK"
else
  PATH_TO_FX="${PATH_TO_FX:-$(find_fx)}"
  if [[ -z "$PATH_TO_FX" || ! -f "$PATH_TO_FX/javafx.controls.jar" ]]; then
    echo "JavaFX not found." >&2
    echo "Download the Linux x64 SDK from https://gluonhq.com/products/javafx/, unzip it into ~," >&2
    echo "or run with PATH_TO_FX=/path/to/javafx-sdk-XX/lib" >&2
    exit 1
  fi
  echo "Using JavaFX from: $PATH_TO_FX"
  # .classpath points IDEs at ./javafx-lib
  if [[ -L javafx-lib || ! -e javafx-lib ]]; then ln -sfn "$PATH_TO_FX" javafx-lib; fi
  FX_PATH=(--module-path "$PATH_TO_FX")
  RUN_PATH="$PATH_TO_FX:out"
fi

rm -rf out
javac ${FX_PATH[@]+"${FX_PATH[@]}"} -d out $(find src -name '*.java')
(cd src && find . -type f ! -name '*.java' -exec cp --parents {} ../out/ \;)

# --enable-native-access silences a JDK 24+ warning
# shellcheck disable=SC2086
exec java ${JAVA_OPTS:-} --enable-native-access=javafx.graphics --module-path "$RUN_PATH" \
  -m passwordmanager/passwordmanager.Main "$@"
