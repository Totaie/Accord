"""Keeps Patchouli pages inside the page, so the book never has to shrink its font.

Patchouli's "resize" overflow mode scales an over-full page's text by a fractional factor, which is
what made the Field Manual's lettering look squashed and blurry. Instead every page is measured with
Minecraft's own glyph widths and anything that would not fit moves to a continuation page.
"""
import io
import os
import re
import zipfile

PAGE_WIDTH = 116          # Patchouli text column, GUI pixels
LINES = {"patchouli:text": 16, "patchouli:spotlight": 10, "patchouli:image": 4, "patchouli:crafting": 5,
         "patchouli:multiblock": 3, "patchouli:smelting": 6}
TITLE_LINES = 3           # a page title plus its separator

_widths = None


def _client_jar():
    """The Minecraft client, for its font: MC_CLIENT_JAR, or where the Modrinth app keeps it (Windows, Linux, Flatpak)."""
    tail = os.path.join("ModrinthApp", "meta", "versions", "1.21.1", "1.21.1.jar")
    home = os.path.expanduser("~")
    places = [os.environ.get("MC_CLIENT_JAR", ""), os.path.join(os.environ.get("APPDATA", ""), tail),
              os.path.join(home, ".local", "share", tail),
              os.path.join(home, ".var", "app", "com.modrinth.ModrinthApp", "data", tail)]
    for p in places:
        if os.path.isfile(p):
            return p
    raise SystemExit("Set MC_CLIENT_JAR to the Minecraft 1.21.1 client jar (its font is needed to fit the pages)")


def _font_widths():
    global _widths
    if _widths is None:
        jar = _client_jar()
        from PIL import Image
        img = Image.open(io.BytesIO(zipfile.ZipFile(jar).read("assets/minecraft/textures/font/ascii.png"))).convert("RGBA")
        _widths = {}
        for code in range(256):
            gx, gy = (code % 16) * 8, (code // 16) * 8
            w = 0
            for x in range(8):
                if any(img.getpixel((gx + x, gy + y))[3] for y in range(8)):
                    w = x + 1
            _widths[code] = 4 if code == 32 else w + 1
    return _widths


def _width(s, bold=False):
    w = _font_widths()
    return sum(w.get(ord(c), 6) + (1 if bold else 0) for c in s)


def _tokens(text):
    """Splits Patchouli markup into (kind, value): word, space, br, li."""
    out = []
    for part in re.split(r"(\$\([^)]*\))", text):
        if part.startswith("$("):
            code = part[2:-1]
            if code == "br":
                out.append(("br", 1))
            elif code == "br2":
                out.append(("br", 2))
            elif code == "li":
                out.append(("li", 0))
            continue
        for w in re.split(r"( )", part):
            if w == " ":
                out.append(("space", 0))
            elif w:
                out.append(("word", w))
    return out


def count_lines(text):
    lines, x = 1, 0
    indent = 0
    for kind, val in _tokens(text):
        if kind == "br":
            lines += val
            x, indent = 0, 0
        elif kind == "li":
            if x:
                lines += 1
            x, indent = 10, 10
        elif kind == "space":
            x += 4
        else:
            w = _width(val)
            if x + w > PAGE_WIDTH and x > indent:
                lines += 1
                x = indent
            x += w
    return lines


def _split_points(text):
    """Places a page may be cut: before paragraphs and list items, then sentence ends."""
    pts = [m.start() for m in re.finditer(r"\$\(br2\)|\$\(li\)", text)]
    if not pts:
        pts = [m.end() for m in re.finditer(r"\. ", text)]
    return [p for p in pts if p > 0]


def _cut(text, budget):
    """Longest prefix (at a split point) that fits in `budget` lines; returns (head, tail)."""
    best = None
    for p in _split_points(text):
        if count_lines(text[:p]) <= budget:
            best = p
    if best is None:
        words = text.split(" ")
        head = ""
        for i, w in enumerate(words):
            trial = (head + " " + w).strip()
            if count_lines(trial) > budget:
                return head, " ".join(words[i:])
            head = trial
        return text, ""
    tail = text[best:]
    for lead in ("$(br2)", "$(br)"):
        if tail.startswith(lead):
            tail = tail[len(lead):]
    return text[:best], tail


def fit_pages(pages):
    """Returns pages with any over-full text continued onto plain text pages."""
    out = []
    for page in pages:
        body = page.get("text")
        kind = page.get("type", "patchouli:text")
        if not body or kind not in LINES:
            out.append(page)
            continue
        budget = LINES[kind] - (TITLE_LINES if page.get("title") else 0)
        if count_lines(body) <= budget:
            out.append(page)
            continue
        head, tail = _cut(body, budget)
        out.append(dict(page, text=head))
        while tail:
            head, tail = _cut(tail, LINES["patchouli:text"])
            cont = {"type": "patchouli:text", "text": head}
            if "flag" in page:
                cont["flag"] = page["flag"]  # a continuation shows in the same environments as its page
            out.append(cont)
    return out
