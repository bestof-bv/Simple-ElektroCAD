#!/usr/bin/env python3
"""Appends translations to core/src/main/resources/i18n/texts.tsv.
usage: i18n_merge.py KEYS TRANSLATIONS...  — KEYS: one key per line (as core/build/i18n-missing.tsv),
TRANSLATIONS: lines "N || nl || fr || en" where N is the line number of the key. Leading/trailing blanks of the key are copied."""
import sys, pathlib, re
root = pathlib.Path(__file__).resolve().parent.parent
keys = pathlib.Path(sys.argv[1]).read_text(encoding='utf-8').split('\n')
rows = {}
for f in sys.argv[2:]:
    for line in pathlib.Path(f).read_text(encoding='utf-8').splitlines():
        if not line.strip(): continue
        parts = [p.strip() for p in line.split(' || ')]
        assert len(parts) == 4, line
        rows[int(parts[0])] = parts[1:]
out = []
for n, k in enumerate(keys, 1):
    if not k: continue
    if n not in rows: print('missing', n, k); continue
    lead = re.match(r'^ *', k).group(0); trail = re.search(r' *$', k).group(0)
    out.append('\t'.join([k] + [lead + t + trail for t in rows[n]]))
tsv = root / 'core/src/main/resources/i18n/texts.tsv'
with tsv.open('a', encoding='utf-8') as fh:
    fh.write('\n'.join(out) + '\n')
print(len(out), 'rows')
