#!/bin/sh
# venue のリソース（モデル・テクスチャ・音・lang・sheet・確認）を全部作り直す。
set -e
cd "$(dirname "$0")"
python3 gen_models.py; python3 gen_items.py; python3 gen_sounds.py; python3 gen_lang.py; python3 make_sheet.py; python3 check_models.py; python3 make_arcade_preview.py; python3 make_train_preview.py; python3 check_assets.py
