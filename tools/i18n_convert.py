#!/usr/bin/env python3
"""Wraps Russian string literals of Kotlin sources in tr("…", args): templates become {0}, {1}…

    tools/i18n_convert.py FILE…      rewrites the files, prints the new keys (one JSON string per line)

Raw strings (\"\"\"…\"\"\"), comments, char literals and literals already inside tr( are left alone.
"""
import json, re, sys

CYR = re.compile(r'[\u0400-\u04ff]')
ID = re.compile(r'[A-Za-z_][A-Za-z0-9_]*')

def unescape(s):
    out, i = [], 0
    while i < len(s):
        c = s[i]
        if c == '\\' and i + 1 < len(s):
            n = s[i + 1]
            out.append({'n': '\n', 't': '\t', 'r': '\r', '"': '"', "'": "'", '\\': '\\', '$': '$', 'b': '\b'}.get(n, '\\' + n))
            i += 2
        else:
            out.append(c); i += 1
    return ''.join(out)

class Conv:
    def __init__(self, src):
        self.s, self.keys = src, []

    def code(self, i, stop=None):
        """Copies code from i until the closing brace when stop='}' (template), returns (text, index after)."""
        s, out, depth = self.s, [], 0
        while i < len(s):
            c = s[i]
            if stop and c == '}' and depth == 0:
                return ''.join(out), i + 1
            if c == '{': depth += 1
            if c == '}': depth -= 1
            if s.startswith('//', i):
                j = s.find('\n', i); j = len(s) if j < 0 else j
                out.append(s[i:j]); i = j; continue
            if s.startswith('/*', i):
                j = s.find('*/', i + 2) + 2
                out.append(s[i:j]); i = j; continue
            if s.startswith('"""', i):
                j = s.find('"""', i + 3)
                while s.startswith('"', j + 3): j += 1
                out.append(s[i:j + 3]); i = j + 3; continue
            if c == "'":
                m = re.match(r"'(\\u[0-9a-fA-F]{4}|\\.|[^'\\])'", s[i:])
                if m: out.append(m.group(0)); i += len(m.group(0)); continue
            if c == '"':
                text, i = self.string(i, ''.join(out))
                out.append(text); continue
            out.append(c); i += 1
        return ''.join(out), i

    def string(self, i, before):
        s = self.s
        i += 1
        parts = []  # ('lit', raw) | ('tpl', code)
        buf = []
        while s[i] != '"':
            c = s[i]
            if c == '\\':
                buf.append(s[i:i + 2]); i += 2; continue
            if c == '$' and s[i + 1] == '{':
                if buf: parts.append(('lit', ''.join(buf))); buf = []
                expr, i = self.code(i + 2, stop='}')
                parts.append(('tpl', expr)); continue
            if c == '$' and ID.match(s, i + 1):
                if buf: parts.append(('lit', ''.join(buf))); buf = []
                m = ID.match(s, i + 1)
                parts.append(('tpl', m.group(0))); i = m.end(); continue
            buf.append(c); i += 1
        if buf: parts.append(('lit', ''.join(buf)))
        i += 1
        lit = ''.join(p[1] for p in parts if p[0] == 'lit')
        original = '"' + ''.join(p[1] if p[0] == 'lit' else '${' + p[1] + '}' for p in parts) + '"'
        if not CYR.search(lit) or re.search(r'\btr\(\s*$', before):
            return original, i
        key, args, n = [], [], 0
        for kind, v in parts:
            if kind == 'lit': key.append(v)
            else: key.append('{%d}' % n); args.append(v.strip()); n += 1
        k = ''.join(key)
        self.keys.append(unescape(k))
        return 'tr("' + k + '"' + ''.join(', ' + a for a in args) + ')', i

def convert(path):
    src = open(path, encoding='utf-8').read()
    c = Conv(src)
    out, _ = c.code(0)
    if c.keys and 'import com.simpleelektrocad.core.i18n.tr' not in out:
        m = list(re.finditer(r'^import .*$', out, re.M))
        at = m[-1].end() if m else re.search(r'^package .*$', out, re.M).end()
        out = out[:at] + '\nimport com.simpleelektrocad.core.i18n.tr' + out[at:]
    open(path, 'w', encoding='utf-8').write(out)
    return c.keys

if __name__ == '__main__':
    for p in sys.argv[1:]:
        for k in convert(p): print(json.dumps(k, ensure_ascii=False))
