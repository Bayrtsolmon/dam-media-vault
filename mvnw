#!/bin/sh
# Minimal Maven Wrapper (script-only): downloads the Maven version named in
# .mvn/wrapper/maven-wrapper.properties once into ~/.m2/wrapper and runs it.
# (Equivalent official wrapper can be regenerated with: mvn -N wrapper:wrapper -Dtype=only-script)
set -e
BASEDIR=$(cd "$(dirname "$0")" && pwd)
URL=$(sed -n 's/^distributionUrl=//p' "$BASEDIR/.mvn/wrapper/maven-wrapper.properties" | tr -d '\r')
NAME=$(basename "$URL" -bin.zip)
HOME_DIR="${MAVEN_USER_HOME:-$HOME/.m2}/wrapper/dists/$NAME"
if [ ! -x "$HOME_DIR/$NAME/bin/mvn" ]; then
  mkdir -p "$HOME_DIR"
  echo "Downloading $URL"
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL -o "$HOME_DIR/$NAME.zip" "$URL"
  else
    wget -q -O "$HOME_DIR/$NAME.zip" "$URL"
  fi
  (cd "$HOME_DIR" && unzip -q -o "$NAME.zip" && rm -f "$NAME.zip")
fi
cd "$BASEDIR"
exec "$HOME_DIR/$NAME/bin/mvn" "$@"
