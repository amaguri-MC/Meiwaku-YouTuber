#!/bin/sh
# ElevatorPlan / CustomerQuiz の自己テスト（javac 単体）
set -e
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="$(mktemp -d)"
M="$ROOT/src/extra/main/java/dev/meiwaku/extra"
javac -d "$OUT" "$M/elevator/ElevatorPlan.java" "$M/logic/CustomerQuiz.java" "$ROOT/tools/extra/test/ElevatorPlanTest.java"
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" ElevatorPlanTest
