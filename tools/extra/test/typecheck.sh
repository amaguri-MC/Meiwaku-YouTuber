#!/bin/sh
# apidump から作ったスタブに対して extra のコードを javac で型チェックする（ここでは Gradle ビルドが使えないため）。
# 使い方: tools/extra/test/typecheck.sh   →  extra のソースに関するエラーだけ表示。
# 注意: スタブは外部ライブラリ(joml/netty/serialization 等)が欠けているので、それ由来のエラーは無視する（extra のソース行だけを表示）。
set -e
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
W=${TMPDIR:-/tmp}/extra-typecheck
rm -rf "$W"; mkdir -p "$W/out" "$W/manual/net/fabricmc/api" "$W/manual/org/slf4j"
python3 "$ROOT/tools/extra/test/stubgen.py" "$W/stubs" 2>&1 | tail -1
echo 'package net.fabricmc.api; public interface ModInitializer { void onInitialize(); }' > "$W/manual/net/fabricmc/api/ModInitializer.java"
echo 'package net.fabricmc.api; public interface ClientModInitializer { void onInitializeClient(); }' > "$W/manual/net/fabricmc/api/ClientModInitializer.java"
echo 'package org.slf4j; public interface Logger { void error(String m, Throwable t); void info(String m); void warn(String m); void error(String m); }' > "$W/manual/org/slf4j/Logger.java"
echo 'package org.slf4j; public class LoggerFactory { public static Logger getLogger(String n) { return null; } }' > "$W/manual/org/slf4j/LoggerFactory.java"
mkdir -p "$W/manual/org/joml"
for c in Vector3fc Quaternionfc Matrix4fc Vector2fc; do echo "package org.joml; public interface $c {}" > "$W/manual/org/joml/$c.java"; done
echo 'package org.joml; public class Vector3f implements Vector3fc {}' > "$W/manual/org/joml/Vector3f.java"
echo 'package org.joml; public class Quaternionf implements Quaternionfc {}' > "$W/manual/org/joml/Quaternionf.java"
echo 'package org.joml; public class Matrix4f implements Matrix4fc {}' > "$W/manual/org/joml/Matrix4f.java"
echo 'package org.joml; public class Vector2f implements Vector2fc {}' > "$W/manual/org/joml/Vector2f.java"
C=$ROOT/src/core/java/dev/meiwaku/core
javac -proc:none -XDshould-stop.ifError=FLOW -Xmaxerrs 100000 -d "$W/out" -sourcepath "$W/stubs:$W/manual" \
  $(find "$ROOT/src/extra/main/java" "$ROOT/src/extra/client/java" -name '*.java') \
  $C/Meiwaku.java $C/MeiwakuTab.java $C/PlayerStatus.java $C/prank/*.java $C/npc/*.java $C/api/MapApi.java > "$W/javac.log" 2>&1 || true
echo "total error lines (stubs含む): $(grep -c 'error:' "$W/javac.log")"
echo "--- extra のソースのエラー ---"
grep -A4 "src/extra.*error:" "$W/javac.log" || echo "(なし)"
