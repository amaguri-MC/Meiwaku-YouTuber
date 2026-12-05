#!/bin/bash
# 司令塔用: meiwaku → 公開リポへ同期（agent/ と、未完の担当は除く）。引数 = 除く担当名
set -e
SRC=/home/claude/meiwaku; DST=/home/claude/meiwaku-youtuber
python3 $SRC/tools/merge.py
cd $DST && git rm -rq --cached . >/dev/null 2>&1 || true
find $DST -mindepth 1 -maxdepth 1 ! -name .git -exec rm -rf {} +
EX=(--exclude=./agent --exclude=./.git --exclude='__pycache__')
for m in "$@"; do EX+=(--exclude=./src/$m --exclude=./tools/$m); done
(cd $SRC && tar "${EX[@]}" -cf - .) | tar -xf - -C $DST
cd $DST
if [ $# -gt 0 ]; then
python3 - "$@" <<'PY'
import json,sys,re
ex=sys.argv[1:]
s=open('build.gradle').read()
for m in ex: s=s.replace(f", '{m}'","")
open('build.gradle','w').write(s)
p='src/core/resources/fabric.mod.json'; d=json.load(open(p))
for k in ('main','client'): d['entrypoints'][k]=[e for e in d['entrypoints'][k] if not any(f'.{m}.' in e for m in ex)]
d['mixins']=[x for x in d['mixins'] if not any(f'.{m}.' in str(x) for m in ex)]
json.dump(d,open(p,'w'),ensure_ascii=False,indent='\t')
PY
fi
grep "def modules" build.gradle
git add -A
