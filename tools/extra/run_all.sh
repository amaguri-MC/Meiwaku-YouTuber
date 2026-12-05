#!/bin/sh
# extra の生成物・検証を一括実行（音 → 画像/モデル → プレビュー → 確認 → API 照合 → 純 Java テスト → 型チェック）
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT/tools/extra"
python3 gen_sounds.py
python3 gen_assets.py
python3 make_sheet.py
python3 check_assets.py
python3 check_api.py
./test/run.sh
./test/typecheck.sh
