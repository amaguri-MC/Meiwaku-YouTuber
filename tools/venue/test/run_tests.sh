#!/bin/sh
# 純 Java（MC非依存）の部品の javac 単体テスト。
set -e
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
W=${TMPDIR:-/tmp}/venue-test; rm -rf "$W"; mkdir -p "$W"
javac -d "$W" "$ROOT"/src/venue/main/java/dev/meiwaku/venue/logic/*.java "$ROOT"/tools/venue/test/VenueLogicTest.java
java -Dstdout.encoding=UTF-8 -cp "$W" VenueLogicTest
