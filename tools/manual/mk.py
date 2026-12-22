"""Manual markdown -> print HTML: python3 tools/manual/mk.py docs/manual-nl.md /tmp/nl.html; then pdf.js."""
import markdown, sys, re, pathlib
src, out = sys.argv[1], sys.argv[2]
md = open(src, encoding='utf-8').read()
md = re.sub(r'\[([^\]]+)\]\(manual-[a-z]{2}\.md\)', r'\1', md)
# python-markdown wants 4 spaces for content nested in a list item; the manuals indent by 3 (GitHub style)
md = re.sub(r'^   (?=\S)', '    ', md, flags=re.M)
md = re.sub(r'^      (?=\S)', '        ', md, flags=re.M)
md = re.sub(r'<td>\n\n(.*?)\n\n</td>', lambda m: '<td>' + re.sub(r'<p><em>([^<]*)</em></p>', r'<p class="why">\1</p>', markdown.markdown(m.group(1), extensions=['tables'])) + '</td>', md, flags=re.S)
md = md.replace('<table><tr>', '<table class="lay"><tr>')
html = markdown.markdown(md, extensions=['tables'])
html = re.sub(r'<p><em>([^<]*)</em></p>', r'<p class="why">\1</p>', html)
for t in ['Первый проект шаг за шагом','Eerste project, stap voor stap','Справочник','Naslag','First project, step by step','Reference','Premier projet, pas à pas','Référence']: html = html.replace('<h2>'+t, '<h2 class="br">'+t)
css = """
/* Colours and shapes from DESIGN.md: paper, ink, frame bar, primary blue, signal amber, square corners. */
@page{size:A4}
body{font-family:'IBM Plex Sans','DejaVu Sans',Arial,sans-serif;font-size:10.5pt;line-height:1.5;color:#111;margin:0}
h1{font-size:20pt;line-height:1.15;color:#e8eaec;background:#1e2328;margin:0 0 6px;padding:14px 16px 12px;border-bottom:4px solid #f9a825}
h1+p{color:#555;font-size:9pt;margin-top:4px}
h2{font-size:15pt;color:#111;margin:26px 0 8px;padding:2px 0 4px 10px;border-left:4px solid #f9a825;border-bottom:1px solid #d3d7dc;page-break-after:avoid}
h2.br{page-break-before:always}
h3{font-size:12.5pt;color:#1565c0;margin:20px 0 4px;padding-bottom:3px;border-bottom:1px solid #d3d7dc;page-break-after:avoid}
h1+p.why{background:none;border:0;padding:0;color:#555;font-size:9pt}
p.why{margin:2px 0 8px;padding:5px 10px;background:#e3eefa;border-left:3px solid #1565c0;color:#0a2e5c;font-size:9.5pt;page-break-after:avoid}
strong{font-weight:700}
ol,ul{padding-left:20px}li{margin:2px 0}ol>li::marker{color:#1565c0;font-weight:700}
table{border-collapse:collapse;width:100%;margin:8px 0;page-break-inside:avoid}
td,th{border:1px solid #d3d7dc;padding:4px 7px;vertical-align:top}
th{background:#1e2328;color:#e8eaec;text-align:left;font-weight:600}
th:empty{display:none}thead:has(th:empty){display:none}
table.lay{page-break-inside:avoid}table.lay td{border:0;padding:4px 8px}
table.lay img{width:100%;height:auto;border:1px solid #d3d7dc;border-radius:4px}
img{max-width:100%;height:auto}
p>img{display:block;margin:8px auto;border:1px solid #d3d7dc;border-radius:4px;max-height:330px;width:auto}
td img{border:1px solid #d3d7dc;box-shadow:0 1px 2px #0000001f}
blockquote{border-left:3px solid #8a939c;margin:8px 0;padding:5px 12px;background:#f3f4f5}
blockquote p{margin:3px 0}
code{font-family:'IBM Plex Mono','DejaVu Sans Mono',monospace;background:#f3f4f5;padding:1px 3px;font-size:9pt}
hr{display:none}a{color:#1565c0;text-decoration:none}"""
base = pathlib.Path(src).resolve().parent.as_uri() + "/"
open(out, 'w', encoding='utf-8').write(f"<!DOCTYPE html><html><head><meta charset='utf-8'><base href='{base}'><style>{css}</style></head><body>{html}</body></html>")
