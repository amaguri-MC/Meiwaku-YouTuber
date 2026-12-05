#!/bin/bash
# PlaybackTimeline / CommentLanes の単体テスト。MC 無しで javac だけで動く。
set -e
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="$(mktemp -d)"
javac -encoding UTF-8 -d "$OUT" \
  "$ROOT/src/core/java/dev/meiwaku/core/replay/Recording.java" \
  "$ROOT/src/replay/main/java/dev/meiwaku/replay/PlaybackTimeline.java" \
  "$ROOT/src/replay/main/java/dev/meiwaku/replay/CommentLanes.java" \
  "$ROOT/tools/replay/test/PlaybackTimelineTest.java"
java -cp "$OUT" PlaybackTimelineTest
rm -rf "$OUT"
