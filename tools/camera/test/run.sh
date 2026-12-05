#!/bin/sh
# SelfieMath / TimeFmt / DroneMath の自己テスト（javac 単体）
set -e
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT="$(mktemp -d)"
M="$ROOT/src/camera/main/java/dev/meiwaku/camera"
javac -d "$OUT" "$M/SelfieMath.java" "$M/TimeFmt.java" "$M/drone/DroneMath.java" \
	"$ROOT/tools/camera/test/SelfieMathTest.java" "$ROOT/tools/camera/test/DroneMathTest.java"
java -cp "$OUT" SelfieMathTest
java -cp "$OUT" DroneMathTest
