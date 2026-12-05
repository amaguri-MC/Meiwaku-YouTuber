#!/bin/sh
# props のリソースを全部作り直す（ドット絵・モデル・データ・音・sheet.png・確認）。
cd "$(dirname "$0")" && python3 gen_items.py && python3 gen_models.py && python3 gen_cart.py && python3 gen_data.py && python3 gen_sounds.py && python3 make_sheet.py && python3 check_assets.py
