#!/bin/sh
# apidump から作ったスタブ（tools/props/test/stubgen.py を流用）に対して venue のコードを javac で型チェックする。
# 使い方: tools/venue/test/typecheck.sh   →  venue のソースに関するエラーだけ表示。
set -e
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
W=${TMPDIR:-/tmp}/venue-typecheck
rm -rf "$W"; mkdir -p "$W/out" "$W/manual/net/fabricmc/api" "$W/manual/org/slf4j" "$W/manual/org/joml" "$W/manual/org/spongepowered/asm/mixin/injection/callback"
python3 "$ROOT/tools/props/test/stubgen.py" "$W/stubs" 2>&1 | tail -1
echo 'package net.fabricmc.api; public interface ModInitializer { void onInitialize(); }' > "$W/manual/net/fabricmc/api/ModInitializer.java"
echo 'package net.fabricmc.api; public interface ClientModInitializer { void onInitializeClient(); }' > "$W/manual/net/fabricmc/api/ClientModInitializer.java"
echo 'package org.slf4j; public interface Logger { void error(String m, Throwable t); void info(String m); void warn(String m); void error(String m); }' > "$W/manual/org/slf4j/Logger.java"
echo 'package org.slf4j; public class LoggerFactory { public static Logger getLogger(String n) { return null; } }' > "$W/manual/org/slf4j/LoggerFactory.java"
for c in Vector3fc Quaternionfc Matrix4fc Vector2fc; do echo "package org.joml; public interface $c {}" > "$W/manual/org/joml/$c.java"; done
echo 'package org.joml; public class Vector3f implements Vector3fc {}' > "$W/manual/org/joml/Vector3f.java"
echo 'package org.joml; public class Quaternionf implements Quaternionfc {}' > "$W/manual/org/joml/Quaternionf.java"
echo 'package org.joml; public class Matrix4f implements Matrix4fc {}' > "$W/manual/org/joml/Matrix4f.java"
echo 'package org.joml; public class Vector2f implements Vector2fc {}' > "$W/manual/org/joml/Vector2f.java"
M="$W/manual/org/spongepowered/asm/mixin"
echo 'package org.spongepowered.asm.mixin; public @interface Mixin { Class<?>[] value() default {}; }' > "$M/Mixin.java"
echo 'package org.spongepowered.asm.mixin.injection; public @interface At { String value(); }' > "$M/injection/At.java"
echo 'package org.spongepowered.asm.mixin.injection; public @interface Inject { String[] method(); At at(); }' > "$M/injection/Inject.java"
echo 'package org.spongepowered.asm.mixin.injection.callback; public class CallbackInfo {}' > "$M/injection/callback/CallbackInfo.java"
C=$ROOT/src/core/java/dev/meiwaku/core
javac -proc:none -XDshould-stop.ifError=FLOW -Xmaxerrs 100000 -d "$W/out" -sourcepath "$W/stubs:$W/manual" \
  $(find "$ROOT/src/venue/main/java" "$ROOT/src/venue/client/java" -name '*.java') \
  $C/Meiwaku.java $C/MeiwakuTab.java $C/prank/*.java $C/npc/*.java $C/api/SeatApi.java > "$W/javac.log" 2>&1 || true
echo "total error lines (stubs含む): $(grep -c 'error:' "$W/javac.log")"
echo "--- venue のソースのエラー ---"
grep -A4 "src/venue.*error:" "$W/javac.log" || echo "(なし)"
