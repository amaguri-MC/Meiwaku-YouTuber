"""agent/lang/*.json と agent/sounds/*.json を core のリソースへマージ（司令塔用）。"""
import json, glob, os, sys
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
lang = {"itemGroup.meiwaku.main": "迷惑系YouTuber", "key.category.meiwaku.main": "迷惑系YouTuber"}
dup = []
for f in sorted(glob.glob(os.path.join(root, "agent/lang/*.json"))):
    for k, v in json.load(open(f, encoding="utf-8")).items():
        if k in lang and lang[k] != v: dup.append((f, k))
        lang[k] = v
out = os.path.join(root, "src/core/resources/assets/meiwaku/lang")
os.makedirs(out, exist_ok=True)
for n in ("ja_jp.json", "en_us.json"):
    json.dump(dict(sorted(lang.items())), open(os.path.join(out, n), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
snd = {}
for f in sorted(glob.glob(os.path.join(root, "agent/sounds/*.json"))):
    for k, v in json.load(open(f, encoding="utf-8")).items():
        if k in snd: dup.append((f, k))
        snd[k] = v
json.dump(snd, open(os.path.join(root, "src/core/resources/assets/meiwaku/sounds.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
# 音ファイルの実在確認
missing = []
for k, v in snd.items():
    for s in v.get("sounds", []):
        name = s if isinstance(s, str) else s.get("name")
        ns, path = name.split(":") if ":" in name else ("minecraft", name)
        if ns != "meiwaku": continue
        hit = glob.glob(os.path.join(root, f"src/*/main/resources/assets/meiwaku/sounds/{path}.ogg")) + glob.glob(os.path.join(root, f"src/core/resources/assets/meiwaku/sounds/{path}.ogg"))
        if not hit: missing.append(name)
print("lang", len(lang), "sounds", len(snd), "dup", dup, "missing_ogg", missing)
