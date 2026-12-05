#!/bin/sh
# MapData の javac テスト。結果は agent/tasks/maps/test.log に書く。
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../../.." && pwd)
OUT=$(mktemp -d)
javac -encoding UTF-8 -d "$OUT" \
  "$ROOT/src/core/java/dev/meiwaku/core/npc/NpcRole.java" \
  "$ROOT/src/maps/main/java/dev/meiwaku/maps/data/MapData.java" \
  "$ROOT/src/maps/main/java/dev/meiwaku/maps/data/TownData.java" \
  "$HERE/MapDataTest.java" 2>&1 | grep -v "Picked up" || true
java -Dstdout.encoding=UTF-8 -cp "$OUT:$ROOT/src/maps/main/resources" MapDataTest "$ROOT/tools/maps/out/manifest.txt" 2>&1 | grep -v "Picked up"
rm -rf "$OUT"
