#!/usr/bin/env python3
"""Writes "middlemanagement.jei.handbook.<item>" lang keys: the title of the handbook page that indexes each item,
read from the pages' item_ids. JEI's info page for the item names that chapter. Classified pages are skipped (no spoilers).
Run after tools/handbook_pages.py:  python3 tools/jei_lang.py
"""
import glob, json, os, re

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'middlemanagement')
LANG = os.path.join(ROOT, 'lang', 'en_us.json')

keys = {}
for path in sorted(glob.glob(os.path.join(ROOT, 'guides', 'middlemanagement', 'handbook', '*.md'))):
    if os.path.basename(path).startswith('classified_'):
        continue
    text = open(path, encoding='utf-8').read()
    front = text.split('---')[1] if text.startswith('---') else ''
    title = re.search(r'title:\s*"?([^"\n]+)"?', front)
    for item in re.findall(r'-\s*middlemanagement:([a-z0-9_]+)', front.split('item_ids:')[1] if 'item_ids:' in front else ''):
        keys.setdefault('middlemanagement.jei.handbook.' + item, title.group(1).strip())

lang = json.load(open(LANG, encoding='utf-8'))
for k in [k for k in lang if k.startswith('middlemanagement.jei.handbook.')]:
    del lang[k]
lang.update(dict(sorted(keys.items())))
with open(LANG, 'w', encoding='utf-8') as f:
    json.dump(lang, f, ensure_ascii=False, indent=2)
    f.write('\n')
print(len(keys), 'items point at a handbook page')
