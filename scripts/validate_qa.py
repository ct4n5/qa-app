#!/usr/bin/env python3
"""qa.json の形式チェック。CI で実行し、壊れた JSON がアプリに配信されるのを防ぐ。"""
import json
import re
import sys

DATE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
path = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/qa.json"
errors = []

with open(path, encoding="utf-8") as f:
    root = json.load(f)

if root.get("schema") != 2:
    errors.append("schema は 2 にしてください")
if not DATE.match(str(root.get("updated", ""))):
    errors.append("updated は YYYY-MM-DD 形式にしてください")

ids = set()
count = 0
for c in root.get("categories", []):
    cid = c.get("id")
    if not cid or cid in ids:
        errors.append(f"カテゴリ id が空か重複しています: {cid!r}")
    ids.add(cid)
    for k in ("title", "items"):
        if not c.get(k):
            errors.append(f"[{cid}] {k} がありません")
    for i, it in enumerate(c.get("items", [])):
        where = f"[{cid} #{i + 1}]"
        count += 1
        for k in ("q", "a"):
            if not str(it.get(k, "")).strip():
                errors.append(f"{where} {k} が空です")
        if not DATE.match(str(it.get("checked", ""))):
            errors.append(f"{where} checked は YYYY-MM-DD 形式にしてください")
        elif it["checked"] > root.get("updated", ""):
            errors.append(f"{where} checked が updated より新しいです（updated も更新してください）")
        if not str(it.get("source", "")).startswith("https://"):
            errors.append(f"{where} source は https:// で始まるURLにしてください")
        if not isinstance(it.get("tags", []), list):
            errors.append(f"{where} tags は配列にしてください")

if count == 0:
    errors.append("Q&A が1件もありません")

if errors:
    print("\n".join(errors))
    sys.exit(1)
print(f"OK: {len(ids)} カテゴリ / {count} 問 / updated {root['updated']}")
