"""Writes the Field Notes into the jar: accords_notes.json, one hidden advancement per note (seen) and per book
page (unlocked). genbook.py reads PAGE_LOCKS from here to lock book entries until their note is seen.

usage: python gen_notes.py [ids.json]   (ids.json from index_ids.py validates every id against the pack)
"""
import json
import os
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from notes_content import CLAIMS, NOTES as TIPS  # noqa: E402
import places_content  # noqa: E402

NOTES = [n + (False,) for n in TIPS] + places_content.notes()

RES = os.path.join(HERE, "src", "main", "resources")
ADV = os.path.join(RES, "data", "accords", "advancement")
# Always readable: the welcome pages, the rules and the politics everyone should be able to look up.
ALWAYS_OPEN = ("a_start", "y_rules", "x_politics")
HIDDEN = {"criteria": {"trigger": {"trigger": "minecraft:impossible"}}, "sends_telemetry_event": False}


def page_locks():
    """Book entries ("cat_entry") unlocked by a note, minus the always-open categories."""
    return sorted({n[5] for n in NOTES if n[5] and not n[5].startswith(ALWAYS_OPEN)})


PAGE_LOCKS = page_locks()


def validate(ids_file):
    ids = json.load(open(ids_file))
    sets = {k: {x.split("\t")[0] for x in v} for k, v in ids.items()}
    kinds = {"item": "item", "place": "item", "hurt_by": "entity", "attack": "entity", "dim": "dimension",
             "structure": "structure", "biome": "biome", "adv": "advancement"}
    bad = []
    for n in NOTES:
        kind, _, values = n[1].partition(":")
        if kind not in kinds:
            continue
        for v in values.split("|"):
            if v.startswith("#") or v.endswith(":*") or v.startswith("minecraft:"):
                continue
            if v not in sets.get(kinds[kind], ()):
                bad.append(f"{n[0]}: {kind} {v}")
        icon = n[4]
        if not icon.startswith("minecraft:") and icon not in sets["item"]:
            bad.append(f"{n[0]}: icon {icon}")
    return bad


def main():
    seen = set()
    assert set(CLAIMS) <= {n[0] for n in NOTES}
    for n in NOTES:
        assert n[0] not in seen, "duplicate note " + n[0]
        seen.add(n[0])
        assert len(n[3]) <= 230, f"{n[0]} is {len(n[3])} chars"
    if len(sys.argv) > 1:
        bad = validate(sys.argv[1])
        if bad:
            print("UNKNOWN IDS:\n  " + "\n  ".join(bad))
            sys.exit(1)
    out = [{"id": i, "trigger": t, "title": ti, "text": tx, "icon": ic, "entry": e, "priority": p}
           | ({"place": True} if pl else {}) | ({"claims": CLAIMS[i]} if i in CLAIMS else {}) for i, t, ti, tx, ic, e, p, pl in NOTES]
    json.dump({"notes": out}, open(os.path.join(RES, "accords_notes.json"), "w", encoding="utf-8"), indent=1,
              ensure_ascii=False)
    for sub, names in (("notes", [n[0] for n in NOTES]), ("book", sorted({n[5] for n in NOTES if n[5]}))):
        d = os.path.join(ADV, sub)
        if os.path.exists(d):
            shutil.rmtree(d)
        os.makedirs(d)
        for name in names:
            json.dump(HIDDEN, open(os.path.join(d, name + ".json"), "w"), indent=1)
    print(f"notes {len(NOTES)}, book pages locked {len(PAGE_LOCKS)}")


if __name__ == "__main__":
    main()
