#!/bin/sh
# channel の純 Java 部品を javac 単体でテストする（MC・Gradle 不要）。
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$(mktemp -d)"
javac -encoding UTF-8 -d "$OUT" \
  "$ROOT/src/core/java/dev/meiwaku/core/prank/PrankType.java" \
  "$ROOT/src/core/java/dev/meiwaku/core/replay/Recording.java" \
  "$ROOT"/src/channel/main/java/dev/meiwaku/channel/logic/*.java \
  "$ROOT/tools/channel/test/ChannelTest.java"
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" ChannelTest
rm -rf "$OUT"
