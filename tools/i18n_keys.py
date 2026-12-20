#!/usr/bin/env python3
"""Lists every tr("…") key in the Kotlin sources (one JSON string per line); enum labels are checked by I18nTest."""
import json, re, sys, pathlib
root = pathlib.Path(__file__).resolve().parent.parent
lit = re.compile(r'\btr\(\s*"((?:[^"\\]|\\.)*)"')
keys = []
def add(k):
    if k not in keys: keys.append(k)
def unescape(s):
    return re.sub(r'\\(.)', lambda m: {'n': '\n', 't': '\t'}.get(m.group(1), m.group(1)), s)
for d in ['core/src/main', 'app/src/main', 'desktop/src/main']:
    for f in sorted((root / d).rglob('*.kt')):
        for m in lit.finditer(f.read_text()):
            add(unescape(m.group(1)))
for k in keys:
    print(json.dumps(k, ensure_ascii=False))
