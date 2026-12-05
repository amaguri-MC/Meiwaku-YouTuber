#!/bin/sh
# MC 非依存部（セリフ表・反応の表）の自己テスト。リポジトリのルートで実行。
set -e
OUT=$(mktemp -d)
javac -encoding UTF-8 -d "$OUT" \
  src/core/java/dev/meiwaku/core/npc/NpcRole.java \
  src/core/java/dev/meiwaku/core/npc/Reaction.java \
  src/core/java/dev/meiwaku/core/prank/PrankType.java \
  src/core/java/dev/meiwaku/core/PlayerStatus.java \
  src/npc/main/java/dev/meiwaku/npc/logic/*.java \
  tools/npc/test/LogicTest.java
java -cp "$OUT" LogicTest
