#!/bin/sh
# Bootstrap Gradle 8.9 wrapper distribution, then delegate.
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
DIST="$HOME/.gradle/wrapper/dists/gradle-8.9-bin/local"
if [ ! -x "$DIST/gradle-8.9/bin/gradle" ]; then
  mkdir -p "$DIST"
  TMP="$DIST/gradle.zip"
  curl -fsSL https://services.gradle.org/distributions/gradle-8.9-bin.zip -o "$TMP"
  unzip -q -o "$TMP" -d "$DIST"
  rm -f "$TMP"
fi
exec "$DIST/gradle-8.9/bin/gradle" -p "$APP_HOME" "$@"
