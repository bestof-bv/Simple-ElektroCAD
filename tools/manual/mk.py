"""User manual: markdown -> a set of A4 landscape sheets (HTML), then pdf.js prints it.

    python3 tools/manual/mk.py docs/manual-nl.md /tmp/nl.html && node tools/manual/pdf.js /tmp/nl.html $PWD/docs/manual-nl.pdf

The text comes only from the markdown, the look only from this file and manual.css. One "##" or "###" is one sheet;
"<!-- page -->" in the markdown starts the next sheet. Pictures stand beside the text, as large as the sheet allows.
Numbered markers on the screenshots come from marks.tsv beside them (written by the desktop test ManualShots); the
numbers are those of the first list on the sheet.
"""
import datetime, html as H, pathlib, re, sys, unicodedata
import markdown
from PIL import Image

src, out = pathlib.Path(sys.argv[1]).resolve(), sys.argv[2]
here, docs = pathlib.Path(__file__).resolve().parent, src.parent
lang = src.stem.split('-')[-1]
L = {
    'nl': dict(manual='Handleiding', chapter='Hoofdstuk', topic='Onderwerp', version='Versie', date='Datum', sheet='Blad', about='Over deze handleiding', language='Taal', lname='Nederlands', rules='Reglement', rname='AREI', systems='Voor'),
    'fr': dict(manual="Mode d'emploi", chapter='Chapitre', topic='Sujet', version='Version', date='Date', sheet='Feuille', about='À propos de ce manuel', language='Langue', lname='Français', rules='Règlement', rname='RGIE', systems='Pour'),
    'en': dict(manual='User manual', chapter='Chapter', topic='Topic', version='Version', date='Date', sheet='Sheet', about='About this manual', language='Language', lname='English', rules='Regulations', rname='AREI', systems='For'),
    'ru': dict(manual='Руководство', chapter='Раздел', topic='Тема', version='Версия', date='Дата', sheet='Лист', about='Об этом руководстве', language='Язык', lname='Русский', rules='Правила', rname='AREI', systems='Для'),
}[lang]
PAGE = '<!-- page -->'
W, GAP, FIG_H = 273.0, 9.0, 131.0        # mm: width of the sheet inside its margins, gutter, tallest picture

md = src.read_text(encoding='utf-8')
version = re.search(r'\d+\.\d+\.\d+', md).group(0)

# ------------------------------------------------------------------ text

ICONS = {
    '↶': '<svg class="ic" viewBox="0 0 24 24"><path d="M9 14 4 9l5-5M4 9h10a6 6 0 0 1 0 12h-3"/></svg>',
    '⋮': '<svg class="ic dots" viewBox="0 0 24 24"><circle cx="12" cy="5" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="12" cy="19" r="2"/></svg>',
    '⠿': '<svg class="ic dots" viewBox="0 0 24 24"><circle cx="8" cy="5" r="2"/><circle cx="8" cy="12" r="2"/><circle cx="8" cy="19" r="2"/><circle cx="16" cy="5" r="2"/><circle cx="16" cy="12" r="2"/><circle cx="16" cy="19" r="2"/></svg>',
}

def slug(t):
    """The anchor GitHub gives a heading, so the links in the markdown work in the PDF too."""
    t = re.sub(r'[*`]', '', t).strip().lower()
    return ''.join('-' if c == ' ' else c for c in t if c in ' -_' or unicodedata.category(c)[0] in 'LNM')

def to_html(t):
    t = re.sub(r'\[([^\]]+)\]\(manual-[a-z]{2}\.md\)', r'\1', t)
    # python-markdown wants 4 spaces for content nested in a list item; the manuals indent by 3 or 2 (GitHub style)
    t = re.sub(r'^      (?=\S)', '        ', t, flags=re.M)
    t = re.sub(r'^   (?=\S)', '    ', t, flags=re.M)
    t = re.sub(r'^  (?=- )', '    ', t, flags=re.M)
    x = markdown.markdown(t.strip(), extensions=['tables'])
    x = re.sub(r'<thead>\s*<tr>\s*(<th></th>\s*)+</tr>\s*</thead>', '', x)
    for a, b in ICONS.items(): x = x.replace(a, b)
    x = re.sub(r'\((<svg.*?</svg>)', r'<span class="nb">(\1</span>', x)
    x = re.sub(r'(<a [^>]*>simple-ecad[^<]*</a>)', r'<span class="nb">\1</span>', x)
    if lang == 'fr': x = re.sub(r' (?=[;:?!»])', '&nbsp;', x).replace('« ', '«&nbsp;')      # no line may start with a mark
    x = re.sub(r'(?<=\d) (?=(?:mm²|mA|A|kA|%|kWh)(?![a-z]))', '&nbsp;', x).replace('€ ', '€&nbsp;')
    return x

def soft(t):
    for w in ('Project|eigenschappen', 'situatie|schema', 'bord|aanzicht', 'раз|вер'): t = t.replace(w.replace('|', ''), w.replace('|', '&shy;'))
    return t

def inline(t): return re.sub(r'^<p>|</p>$', '', to_html(t))

# ------------------------------------------------------------------ pictures

marks = {}
def marks_of(path):
    f = path.parent / 'marks.tsv'
    if f not in marks:
        marks[f] = {}
        for line in (f.read_text().splitlines() if f.exists() else []):
            name, n, *r = line.split('\t'); marks[f].setdefault(name, []).append((n, *map(float, r)))
    return marks[f].get(path.stem, [])

class Pic:
    def __init__(self, tag):
        self.src = re.search(r'src="([^"]+)"', tag).group(1)
        self.alt = H.unescape(re.search(r'alt="([^"]*)"', tag).group(1))
        w, h = Image.open(docs / self.src).size
        self.ratio = w / h
        self.marks = marks_of(docs / self.src)
        self.kind = 'phone' if self.ratio < .7 else 'window' if 'windows' in self.src else 'sheet'
    def html(self, width):
        m = ''
        for n, x, y, w, h in self.marks:
            box = f'<i style="left:{x*100:.2f}%;top:{y*100:.2f}%;width:{w*100:.2f}%;height:{h*100:.2f}%"></i>' if w else ''
            if not w: bx, by = x * 100, y * 100
            elif self.kind == 'window' and x + w < .2:                                                              # in the left panel: beside it, the names stay readable
                off = 100 * 2.9 / width; bx, by = (x * 100 - off if x + w / 2 < .1 else (x + w) * 100 + off), (y + h / 2) * 100
            elif self.kind == 'window': bx, by = (x + w / 2) * 100, y * 100 - 100 * 3.4 / (width / self.ratio)
            elif (w < .21 or w < .3 and x > .5) and x > .05 and x + w < .95:                                       # a small field: its neighbours stay readable
                off = 100 * 2.9 / (width / self.ratio); bx, by = (x + w / 2) * 100, y * 100 - off
            elif x > .7: bx, by = (x + w) * 100 + 100 * 2.6 / width, (y + h / 2) * 100       # right edge: outside the phone
            else: bx, by = x * 100 - 100 * 2.6 / width, (y + h / 2) * 100
            m += f'{box}<b style="left:{bx:.2f}%;top:{by:.2f}%">{n}</b>'
        room = ';margin-right:5mm' if self.kind == 'phone' and any(x > .7 for _, x, *_ in self.marks) else ''      # for the marker beside it
        return (f'<figure class="{self.kind}" style="width:{width:.1f}mm{room}"><div class="pic"><img src="{self.src}" alt="{H.escape(self.alt)}">{m}</div>'
                f'<figcaption>{H.escape(self.alt)}</figcaption></figure>')

def arrange(pics):
    """Widths of the pictures (mm), so that the text keeps a readable column."""
    phones = [p for p in pics if p.kind == 'phone']; wide = [p for p in pics if p.kind != 'phone']
    if not wide:
        h = {1: FIG_H, 2: FIG_H}.get(len(phones), 124.0)
        return [h * p.ratio for p in pics]
    if not phones and len(wide) > 1:        # above each other, each with its caption
        w = min(W - GAP - 82, (FIG_H - 9.0 * len(wide)) / sum(1 / p.ratio for p in wide))
        return [w] * len(wide)
    if not phones: return [min(W - GAP - 82, FIG_H * wide[0].ratio)]
    h = 126.0; used = sum(h * p.ratio + GAP for p in phones)
    return [h * p.ratio if p.kind == 'phone' else min(W - used - GAP - 80, FIG_H * p.ratio) for p in pics]

# ------------------------------------------------------------------ sheets

sheets = []      # dicts: html, chapter, topic, cls
index = []       # contents: level, number, title, anchor, sheet number

def sheet(body, chapter='', topic='', cls=''): sheets.append(dict(body=body, chapter=chapter, topic=topic, cls=cls))

def head(level, title, why='', anchor=None, more=False):
    m = re.match(r'(\S+) (\d+)\. (.*)', title)
    a = '' if more else f' id="{anchor or slug(title)}"'
    tag = 'p class="h"' if more else level
    end = 'p' if more else level
    no = f'<span class="no">{m[2]}</span>' if m else ''
    return (f'<header class="head{" step" if m else ""}">{no}<div><{tag}{a}>{inline(m[3] if m else title)}</{end}>'
            + (f'<p class="why">{inline(why)}</p>' if why else '') + '</div></header>')

def split_why(t):
    m = re.match(r'\s*\*(?!\*)([^*]+)\*\s*\n', t)
    return (m[1].replace('\n', ' '), t[m.end():]) if m else ('', t)

def content(level, title, text, chapter):
    """One heading of the markdown: a sheet for every part."""
    why, text = split_why(text)
    m = re.match(r'(\S+) (\d+)\. (.*)', title)
    index.append((level, m[2] if m else '', m[3] if m else title, slug(title), len(sheets) + 1))
    for i, part in enumerate(text.split(PAGE)):
        rows = re.findall(r'^\| (<img [^>]+>) \| (.*?) \|$', part, re.M)
        part = re.sub(r'\| \| \|\n\|---\|---\|\n(?:\| <img.*\n)+', '', part)
        pics = [Pic(t) for t in re.findall(r'<img [^>]+>', part)]
        part = re.sub(r'<img [^>]+>|</?table>|</?tr>|</?td[^>]*>', '', part)
        t = to_html(part)
        if any(p.marks for p in pics) and not t.lstrip().startswith('<ol') and '<ol>' not in t: t = t.replace('<ul>', '<ul class="keyed">', 1)
        h = head('h2' if level == 2 else 'h3', title, why if i == 0 else '', more=i > 0)
        topic = '' if level == 2 else (f'{m[1]} {m[2]}. {m[3]}' if m else title)
        if rows:
            grid = ''.join(f'<figure class="sheet"><div class="pic">{im}</div><figcaption>{inline(c)}</figcaption></figure>' for im, c in rows)
            body = f'<div class="row"><div class="text">{t}</div><div class="grid6">{grid}</div></div>'
        elif pics:
            ws = arrange(pics)
            two = len(pics) == 1 and pics[0].kind == 'phone'
            figs = ''.join(p.html(w) for p, w in zip(pics, ws))
            if len(pics) > 1 and all(p.kind != 'phone' for p in pics): figs = f'<div class="stack">{figs}</div>'
            body = f'<div class="row"><div class="text{" two" if two else ""}">{t}</div>{figs}</div>'
        else: body = f'<div class="text two full">{t}</div>'
        sheet(h + body, chapter, topic)

# ------------------------------------------------------------------ the parts of the manual, in the order of the markdown

title, rest = re.match(r'# ([^\n]*)\n(.*)', md, re.S).groups()
blocks = re.split(r'^## (.*)\n', re.sub(r'^---\n', '', rest, flags=re.M), flags=re.M)
intro, parts = blocks[0], list(zip(blocks[1::2], blocks[2::2]))
product, subtitle = [t.strip() for t in title.split('—', 1)]
(toc, _), need, install, screen, first, own, energy, pro, ref, words, faq = parts

ruler = (''.join(f'<span class="c" style="left:{(i+.5)*10}%">{i+1}</span>' for i in range(10)) + ''.join(f'<span class="r" style="top:{(i+.5)*100/6:.2f}%">{c}</span>' for i, c in enumerate('ABCDEF')))
LOGO = '<svg class="logo" viewBox="22 22 64 64"><path fill="#F9A825" fill-rule="evenodd" d="M22.3,22.3H85.7V85.7H22.3z M27,27V81H81V27z"/><path fill="#F9A825" d="M58.6,31.1L40.3,58.6L54,58.6L49.4,76.9L67.7,49.4L54,49.4z"/></svg>'
cell = lambda k, v: f'<div><small>{k}</small><span>{v}</span></div>'
today = datetime.date.today()
sheet(f'''<div class="ruler">{ruler}</div><div class="drawing">{(here / "cover.svg").read_text(encoding="utf-8")}</div>
<div class="block"><div class="name">{LOGO}<div><h1>{product}</h1><p>{subtitle[0].upper() + subtitle[1:]}</p></div></div>
<div class="cells">{cell(L["version"], version)}{cell(L["date"], today.strftime("%d/%m/%Y"))}{cell(L["language"], L["lname"])}{cell(L["rules"], L["rname"])}{cell(L["systems"], "Android, Windows")}{cell(L["sheet"], "1 / @@N@@")}</div></div>''', cls='cover')
sheet('@@TOC@@', toc, '')

# about: what you get, each with a picture of it
intro = re.sub(r'^\s*\*.*?\*\n', '', intro, count=1, flags=re.S)
lead, bullets, after = re.match(r'(.*?)\n\n((?:(?:- |  )[^\n]*\n)+)\n(.*)', intro.strip() + '\n', re.S).groups()
shots = ['img/s2_eendraadschema.jpg', 'img/s3_situatieschema.jpg', ('img/' if lang == 'ru' else f'img/{lang}/') + '12_schema_errors.png', 'img/s1_titelblad.jpg']
gets = ''.join(f'<figure class="sheet"><div class="pic"><img src="{p}" alt=""></div><figcaption>{inline(re.sub(chr(10) + " *", " ", b).rstrip(";."))}</figcaption></figure>'
               for p, b in zip(shots, re.findall(r'^- (.*(?:\n  .*)*)', bullets, re.M)))
sheet(head('h2', L['about'], lead.replace(chr(10), ' '), anchor='about') + f'<div class="row"><div class="text">{to_html(after)}</div><div class="grid4">{gets}</div></div>', L['about'])

# what you need + installation: one sheet, three columns
index.append((2, '', need[0], slug(need[0]), len(sheets) + 1)); index.append((2, '', install[0], slug(install[0]), len(sheets) + 1))
subs = re.split(r'^### (.*)\n', install[1], flags=re.M)
cols = ''.join(f'<section><h3 id="{slug(t)}">{t}</h3>{to_html(x)}</section>' for t, x in zip(subs[1::2], subs[2::2]))
sheet(head('h2', install[0]) + f'<div class="three"><section class="need"><h3 id="{slug(need[0])}">{need[0]}</h3>{to_html(need[1])}</section>{cols}</div>', install[0])

content(2, screen[0], screen[1], screen[0])

# the first project: nine steps, drawn as nine circuits on one busbar
steps = re.split(r'^### (.*)\n', first[1], flags=re.M)
opener = len(sheets); index.append((2, '', first[0], slug(first[0]), opener + 1)); sheet('', first[0], cls='opener')
for t, x in zip(steps[1::2], steps[2::2]): content(3, t, x, first[0])
nine = [i for i in index if i[0] == 3]
X = lambda i: 27 + i * 27.4
bus = '<path class="thick" d="M10 86H260"/><path d="M10 86V104"/><path d="M7.6 100.5 10 104.5l2.4-4"/>'
for i, _ in enumerate(nine): bus += f'<circle cx="{X(i)}" cy="86" r="1.1"/><path d="M{X(i)} 86V75m-1.7-1.7 3.4 3.4m0-3.4-3.4 3.4M{X(i)} 75l-4.6-9.2M{X(i)} 65.8V46"/>'
tags = ''.join(f'<a href="#{a}" style="left:{X(i)}mm"><span class="no">{n}</span><span class="t">{soft(inline(t))}</span></a><span class="pg" style="left:{X(i)}mm">{L["sheet"]} {p}</span>' for i, (_, n, t, a, p) in enumerate(nine))
sheets[opener]['body'] = f'<h2 id="{slug(first[0])}">{first[0]}</h2><p class="lead">{inline(steps[0])}</p><div class="bus"><svg viewBox="0 0 273 110">{bus}</svg>{tags}</div>'

# a project of your own: the order of work as the cells of a title block
index.append((2, '', own[0], slug(own[0]), len(sheets) + 1))
sheet(head('h2', own[0]) + '<div class="nine">' + to_html(own[1]) + '</div>', own[0])

content(2, energy[0], energy[1], energy[0])

def chapter(part):
    """A chapter with sub-headings: every "<!-- page -->" is a sheet, the sub-headings stay in the text."""
    t = part[0]; index.append((2, '', t, slug(t), len(sheets) + 1))
    for i, x in enumerate(part[1].split(PAGE)):
        x = x.strip()
        pics = [Pic(p) for p in re.findall(r'<img [^>]+>', x)]
        x = re.sub(r'<img [^>]+>|</?table>|</?tr>|</?td[^>]*>', '', x)
        m = re.match(r'### (.*)\n', x); topic = ''
        if m and i: topic, x = m[1], x[m.end():]
        h = head('h2', t) if i == 0 else head('h3', topic, anchor=slug(topic))
        b = re.sub(r'<h3>(.*?)</h3>', lambda k: f'<h3 id="{slug(re.sub("<[^>]+>", "", k[1]))}">{k[1]}</h3>', to_html(x))
        if pics and pics[0].ratio > 2.5: b = f'<div class="text two full">{b}</div><div class="strip">{pics[0].html(W)}</div>'
        elif pics: b = f'<div class="row"><div class="text">{b}</div>{"".join(p.html(w) for p, w in zip(pics, arrange(pics)))}</div>'
        else: b = f'<div class="text {"menu" if part is ref and i == 0 else "two full"}">{b}</div>'
        sheet(h + b, t, re.sub('<[^>]+>', '', inline(topic)) if topic else '')
chapter(pro); chapter(ref)

rows = re.findall(r'^\| \*\*(.*?)\*\* \| (.*) \|$', words[1], re.M)
index.append((2, '', words[0], slug(words[0]), len(sheets) + 1))
sheet(head('h2', words[0]) + '<dl class="words">' + ''.join(f'<div><dt>{a}</dt><dd>{inline(b)}</dd></div>' for a, b in rows) + '</dl>', words[0])

qa = re.findall(r'^\*\*(.*?)\*\*\n(.*?)(?=\n\n\*\*|\Z)', faq[1].strip(), re.M | re.S)
index.append((2, '', faq[0], slug(faq[0]), len(sheets) + 1))
sheet(head('h2', faq[0]) + '<div class="faq">' + ''.join(f'<section><h4>{q}</h4>{to_html(a)}</section>' for q, a in qa) + '</div>', faq[0])

# ------------------------------------------------------------------ contents, title blocks, output

line = lambda i: f'<li><a href="#{i[3]}">{f"<span class=no>{i[1]}</span>" if i[1] else ""}<span class="t">{inline(i[2])}</span><span class="pg">{i[4]}</span></a></li>'
k = next(n for n, i in enumerate(index) if i[3] == slug(first[0]))
chapters = [i for i in index if i[0] == 2]
about = (2, '', L['about'], 'about', 3)
sheets[1]['body'] = (head('h2', toc) + f'<div class="toc"><ol>{"".join(line(i) for i in [about] + chapters)}</ol>'
                     f'<div class="steps"><p>{first[0]}</p><ol>{"".join(line(i) for i in nine)}</ol></div></div>')
n = len(sheets); doc = ''
for i, s in enumerate(sheets, 1):
    foot = '' if s['cls'] == 'cover' else (f'<footer><div class="me">{LOGO}<div><small>{L["manual"]}</small><span>{product}</span></div></div>{cell(L["chapter"], s["chapter"]) if s["topic"] else cell(L["chapter"], s["chapter"]).replace("<div>", chr(60) + "div class=wide>")}'
            f'{cell(L["topic"], s["topic"]) if s["topic"] else ""}{cell(L["version"], version)}{cell(L["sheet"], f"{i} / {n}")}</footer>')
    doc += f'<article class="page {s["cls"]}"><div class="body">{s["body"].replace("@@N@@", str(n))}</div>{foot}</article>\n'
css = (here / 'manual.css').read_text(encoding='utf-8').replace('url(fonts/', f'url({here.as_uri()}/fonts/')
pathlib.Path(out).write_text(f'<!DOCTYPE html><html lang="{lang}"><head><meta charset="utf-8"><title>{H.escape(product)} – {H.escape(subtitle)}</title><base href="{docs.as_uri()}/"><style>{css}</style></head><body>{doc}</body></html>', encoding='utf-8')
print(f'{lang}: {n} sheets')
