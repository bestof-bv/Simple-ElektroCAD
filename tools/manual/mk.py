"""Manual markdown -> print HTML: python3 tools/manual/mk.py docs/manual-nl.md /tmp/nl.html; then pdf.js."""
import markdown, sys, re, pathlib
src, out = sys.argv[1], sys.argv[2]
md = open(src, encoding='utf-8').read()
md = re.sub(r'\[([^\]]+)\]\(manual-[a-z]{2}\.md\)', r'\1', md)
md = re.sub(r'<td>\n\n(.*?)\n\n</td>', lambda m: '<td>' + markdown.markdown(m.group(1), extensions=['tables']) + '</td>', md, flags=re.S)
md = md.replace('<table><tr>', '<table class="lay"><tr>')
html = markdown.markdown(md, extensions=['tables'])
for t in ['Первый проект шаг за шагом','Eerste project, stap voor stap','Справочник','Naslag','First project, step by step','Reference','Premier projet, pas à pas','Référence']: html = html.replace('<h2>'+t, '<h2 class="br">'+t)
css = """@page{size:A4}body{font-family:'DejaVu Sans',Arial,sans-serif;font-size:10pt;line-height:1.45;color:#111;margin:0}
h1{font-size:21pt;border-bottom:3px solid #1565c0;padding-bottom:6px}h2{font-size:15pt;color:#1565c0;margin-top:22px;page-break-after:avoid}h2.br{page-break-before:always}
h1+p+p+p+blockquote{}h3{font-size:12.5pt;color:#0d3c7a;margin-top:18px;page-break-after:avoid}
table{border-collapse:collapse;width:100%;margin:8px 0;page-break-inside:avoid}td,th{border:1px solid #bbb;padding:4px 6px;vertical-align:top}
th{background:#eef3fa}table.lay{page-break-inside:avoid}table.lay td{border:0;padding:4px 8px}h3{page-break-before:auto}table.lay img{width:100%;height:auto;border:1px solid #ccc;border-radius:6px}
img{max-width:100%;height:auto}p>img{display:block;margin:8px auto;border:1px solid #ccc;border-radius:4px;max-height:330px;width:auto}
td img{border:1px solid #ccc}
blockquote{border-left:4px solid #1565c0;margin:8px 0;padding:4px 12px;background:#f5f8fc}
code{background:#f1f1f1;padding:1px 3px}hr{display:none}a{color:#1565c0;text-decoration:none}"""
base = pathlib.Path(src).resolve().parent.as_uri() + "/"
open(out, 'w', encoding='utf-8').write(f"<!DOCTYPE html><html><head><meta charset='utf-8'><base href='{base}'><style>{css}</style></head><body>{html}</body></html>")
