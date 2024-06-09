#!/usr/bin/env bash
# Build and run the JavaFX Password Manager on Linux.
#
# Needs a JDK 17+ (javac, not just a JRE) and a JavaFX SDK:
#   - Any distro: download the "Linux x64 SDK" from https://gluonhq.com/products/javafx/
#     and unzip it in your home folder or ~/Downloads (picked up automatically),
#     or point PATH_TO_FX at its lib/ folder.
#   - Debian/Ubuntu shortcut: `sudo apt install openjfx` (auto-detected). It ships JavaFX 11,
#     so you'll see a harmless "FXML ... version 18 ... runtime of version 11" warning.
#
# It also links ./javafx-lib to that JavaFX, which the Eclipse/VS Code .classpath points at.
#
# Extra JVM flags go in JAVA_OPTS, e.g. render at 2x for crisp screenshots:
#   JAVA_OPTS="-Dglass.gtk.uiScale=2" ./run.sh
set -euo pipefail

# Make a user-supplied PATH_TO_FX absolute before changing directory.
if [[ -n "${PATH_TO_FX:-}" && -d "$PATH_TO_FX" ]]; then PATH_TO_FX="$(cd "$PATH_TO_FX" && pwd)"; fi

# The app opens PasswordFiles/adminPasswords.txt with a relative path,
# so always run from the project folder.
cd "$(dirname "$0")"

find_fx() {
  local base d
  for base in "$HOME" "$HOME/Downloads" /opt; do          # newest SDK in each spot first
    for d in $(ls -d "$base"/javafx-sdk-*/lib 2>/dev/null | sort -rV); do
      if [[ -f "$d/javafx.controls.jar" ]]; then echo "$d"; return; fi
    done
  done
  if [[ -f /usr/share/openjfx/lib/javafx.controls.jar ]]; then echo /usr/share/openjfx/lib; fi
}
PATH_TO_FX="${PATH_TO_FX:-$(find_fx)}"

if [[ -z "$PATH_TO_FX" || ! -f "$PATH_TO_FX/javafx.controls.jar" ]]; then
  echo "JavaFX SDK not found." >&2
  echo "Download the Linux x64 SDK from https://gluonhq.com/products/javafx/, unzip it into ~," >&2
  echo "or run with PATH_TO_FX=/path/to/javafx-sdk-XX/lib" >&2
  exit 1
fi
if ! command -v javac >/dev/null; then
  echo "javac not found: install a JDK 17+ (e.g. openjdk-21-jdk / java-21-openjdk-devel / jdk21-openjdk)." >&2
  exit 1
fi
echo "Using JavaFX from: $PATH_TO_FX"

# Point ./javafx-lib at the same JavaFX so VS Code / Eclipse can resolve it (see .classpath).
if [[ -L javafx-lib || ! -e javafx-lib ]]; then ln -sfn "$PATH_TO_FX" javafx-lib; fi

# Compile the module, then copy FXML/CSS/images next to the classes.
rm -rf out
javac --module-path "$PATH_TO_FX" -d out $(find src -name '*.java')
(cd src && find . -type f ! -name '*.java' -exec cp --parents {} ../out/ \;)

# shellcheck disable=SC2086  # JAVA_OPTS is meant to word-split
exec java ${JAVA_OPTS:-} --module-path "$PATH_TO_FX:out" -m PasswordManager/application.Main "$@"
