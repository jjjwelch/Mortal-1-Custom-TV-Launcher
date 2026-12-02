#!/bin/sh
# Renders every reticle portrait (BodyArt.java) on a PC with plain Java, using tiny stand-ins for the
# few android.graphics classes it needs. Output: /tmp/bodies.png
set -e
cd "$(dirname "$0")"
OUT=$(mktemp -d)
javac -d "$OUT" $(find stub -name '*.java') ../../app/src/main/java/dev/mortal1/launcher/BodyArt.java Preview.java
java -cp "$OUT" Preview
