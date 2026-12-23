#!/usr/bin/env python3
"""Convert android/legal/*.md into the offline HTML pages bundled in the app (assets/legal)."""
import html, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "..", "legal")
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "legal")

CSS = """body{font:16px/1.55 system-ui,sans-serif;margin:0;padding:16px 18px 40px;color:#1b1b1b;background:#fff}
h1{font-size:1.5em}h2{font-size:1.15em;margin-top:1.6em}a{color:#0b6e4f;word-break:break-word}
table{border-collapse:collapse;width:100%;font-size:.9em;margin:1em 0}td,th{border:1px solid #ccc;padding:6px;vertical-align:top;text-align:left}
code{background:#8881;padding:1px 4px;border-radius:4px}
@media(prefers-color-scheme:dark){body{color:#e6e6e6;background:#121212}a{color:#6fd3a8}td,th{border-color:#444}}"""

def inline(t):
    t = html.escape(t, quote=False)
    t = re.sub(r"`([^`]+)`", r"<code>\1</code>", t)
    t = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", t)
    t = re.sub(r"\*([^*]+)\*", r"<em>\1</em>", t)
    t = re.sub(r"(https?://[^\s<)]+[^\s<).,;])", r'<a href="\1">\1</a>', t)
    return t

def convert(md):
    out, lines, i = [], md.split("\n"), 0
    while i < len(lines):
        l = lines[i]
        if l.startswith("# "): out.append("<h1>%s</h1>" % inline(l[2:]))
        elif l.startswith("### "): out.append("<h3>%s</h3>" % inline(l[4:]))
        elif l.startswith("## "): out.append("<h2>%s</h2>" % inline(l[3:]))
        elif l.startswith("|"):
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                rows.append([c.strip() for c in lines[i].strip().strip("|").split("|")]); i += 1
            i -= 1
            rows = [r for r in rows if not all(re.fullmatch(r"-+", c) for c in r)]
            h = "".join("<th>%s</th>" % inline(c) for c in rows[0])
            b = "".join("<tr>%s</tr>" % "".join("<td>%s</td>" % inline(c) for c in r) for r in rows[1:])
            out.append("<table><tr>%s</tr>%s</table>" % (h, b))
        elif re.match(r"^(- |\d+\. )", l):
            tag = "ol" if l[0].isdigit() else "ul"; items = []
            while i < len(lines) and re.match(r"^(- |\d+\. )", lines[i]):
                items.append("<li>%s</li>" % inline(re.sub(r"^(- |\d+\. )", "", lines[i]))); i += 1
            i -= 1
            out.append("<%s>%s</%s>" % (tag, "".join(items), tag))
        elif l.strip(): out.append("<p>%s</p>" % inline(l))
        i += 1
    return "\n".join(out)

os.makedirs(OUT, exist_ok=True)
for name in ("privacy", "terms", "security", "disclaimer"):
    md = open(os.path.join(SRC, name + ".md"), encoding="utf-8").read()
    title = md.split("\n", 1)[0].lstrip("# ")
    page = ('<!doctype html><html><head><meta charset="utf-8">'
            '<meta name="viewport" content="width=device-width,initial-scale=1">'
            '<title>%s</title><style>%s</style></head><body>%s</body></html>') % (html.escape(title), CSS, convert(md))
    open(os.path.join(OUT, name + ".html"), "w", encoding="utf-8").write(page)
    print("wrote", name + ".html")
