"""Generates the Brass Accord Handbook (Patchouli) and the same text as Markdown.

usage: python genbook.py [markdown_out]
Book source is BOOK below: categories -> entries -> pages. A page is a list of blocks:
  "text"              a paragraph
  ["a", "b"]          a bullet list
  ("h", "Heading")    a bold line
A page can also be {"claims": page, "open": page}: the first shows where land can be claimed, the second where the server
has claims switched off. An entry with "claims": True or False only exists on one of the two (see BrassClient).
Writes src/main/resources/assets/accords/patchouli_books/handbook/en_us/** and, if given, a Markdown file.
"""
import json
import os
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "src", "main", "resources", "assets", "accords", "patchouli_books", "handbook", "en_us")
sys.path.insert(0, HERE)
from book_content import BOOK, TITLE, SUBTITLE, LANDING  # noqa: E402
from pagefit import fit_pages  # noqa: E402
from gen_notes import PAGE_LOCKS  # noqa: E402
import places_content  # noqa: E402

# After Building & Design: the places the player has been to.
_at = [c["id"] for c in BOOK].index("k_build")
BOOK = BOOK[:_at] + [places_content.book_category()] + BOOK[_at:]

BOOK_JSON = os.path.join(HERE, "src", "main", "resources", "data", "accords", "patchouli_books", "handbook", "book.json")


def patchouli_text(page):
    parts = []
    for block in page:
        if isinstance(block, list):
            parts.append("".join("$(li)" + item for item in block))
        elif isinstance(block, tuple):
            parts.append("$(l)" + block[1] + "$()")
        else:
            parts.append(block)
    out = ""
    heading = False
    for i, p in enumerate(parts):
        if i and not p.startswith("$(li)"):
            out += "$(br)" if heading else "$(br2)"
        out += p
        heading = isinstance(page[i], tuple)
    return out


CLAIMS, OPEN = "accords:claims", "!accords:claims"


def variants(page):
    """[(flag or None, page)]"""
    return [(CLAIMS, page["claims"]), (OPEN, page["open"])] if isinstance(page, dict) else [(None, page)]


def markdown_page(page):
    if isinstance(page, dict):
        page = page["claims"]
    lines = []
    for block in page:
        if isinstance(block, list):
            lines += ["- " + item for item in block]
            lines.append("")
        elif isinstance(block, tuple):
            lines += ["**" + block[1] + "**", ""]
        else:
            lines += [block, ""]
    return "\n".join(lines)


def strip_codes(text):
    import re
    text = re.sub(r"\$\((l|item|thing|2|4|6|o)\)", "", text)
    return text.replace("$()", "")


def main():
    book = json.load(open(BOOK_JSON, encoding="utf-8"))
    book.update({"name": TITLE, "subtitle": SUBTITLE, "landing_text": LANDING, "show_progress": True,
                 "model": "patchouli:book_brown", "book_texture": "patchouli:textures/gui/book_brown.png"})
    json.dump(book, open(BOOK_JSON, "w", encoding="utf-8"), indent=2, ensure_ascii=False)
    if os.path.exists(OUT):
        shutil.rmtree(OUT)
    os.makedirs(os.path.join(OUT, "categories"))
    md = ["# " + TITLE, "", "*" + SUBTITLE + "*", "", strip_codes(LANDING.replace("$(br2)", "\n\n")), ""]
    for ci, cat in enumerate(BOOK):
        cid = cat["id"]
        json.dump({"name": cat["name"], "description": cat["description"], "icon": cat["icon"], "sortnum": ci},
                  open(os.path.join(OUT, "categories", cid + ".json"), "w", encoding="utf-8"), indent=2, ensure_ascii=False)
        os.makedirs(os.path.join(OUT, "entries", cid), exist_ok=True)
        md += ["## " + cat["name"], "", "*" + cat["description"] + "*", ""]
        for ei, entry in enumerate(cat["entries"]):
            pages = []
            for pi, page in enumerate(entry["pages"]):
                for flag, blocks in variants(page):
                    p = {"type": "patchouli:text", "text": patchouli_text(blocks)}
                    if pi == 0:
                        p["title"] = entry["name"]
                    if flag:
                        p["flag"] = flag
                    pages.append(p)
            data = {"name": entry["name"], "icon": entry["icon"], "category": "accords:" + cid,
                    "sortnum": ei, "pages": fit_pages(pages)}
            if "claims" in entry:
                data["flag"] = CLAIMS if entry["claims"] else OPEN
            if ci == 0 and ei == 0:
                data["priority"] = True
            if cid + "_" + entry["id"] in PAGE_LOCKS:
                # The page appears when its Field Note is first seen in game (see gen_notes.py).
                data["advancement"] = "accords:book/" + cid + "_" + entry["id"]
            json.dump(data, open(os.path.join(OUT, "entries", cid, entry["id"] + ".json"), "w", encoding="utf-8"),
                      indent=2, ensure_ascii=False)
            md += ["### " + entry["name"], ""]
            for page in entry["pages"]:
                md.append(strip_codes(markdown_page(page)))
    if len(sys.argv) > 1:
        open(sys.argv[1], "w", encoding="utf-8").write("\n".join(md))
    print("categories", len(BOOK), "entries", sum(len(c["entries"]) for c in BOOK))


main()
