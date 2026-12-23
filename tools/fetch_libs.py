#!/usr/bin/env python3
"""Downloads the jars the mods compile against into mods/<name>/libs. They belong to their authors, so they are
not in this repository. Usage: python3 tools/fetch_libs.py [mod name]"""
import hashlib, io, json, pathlib, sys, urllib.request, zipfile

root = pathlib.Path(__file__).resolve().parent.parent
UA = {"User-Agent": "accord-tools/1.0"}
PARENTS = {  # jars that are packed inside another mod
    "create-1.21.1-6.0.10.jar": None, "sable-neoforge-1.21.1-2.0.7.jar": None,
    "create-aeronautics-bundled-1.21.1-1.3.3.jar": "https://cdn.modrinth.com/data/oWaK0Q19/versions/demX2roU/create-aeronautics-bundled-1.21.1-1.3.3.jar"}
cache = {}

def get(url):
    if url not in cache:
        cache[url] = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=300).read()
    return cache[url]

def without(data, name):  # one library carries a compiler plugin entry without the plugin, which stops javac
    src, out = zipfile.ZipFile(io.BytesIO(data)), io.BytesIO()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for i in src.infolist():
            if i.filename != name: z.writestr(i, src.read(i))
    return out.getvalue()

def sha(b): return hashlib.sha1(b).hexdigest()

for lj in sorted(root.glob("mods/*/libs.json")):
    if len(sys.argv) > 1 and lj.parent.name != sys.argv[1]: continue
    libs = lj.parent / "libs"; libs.mkdir(exist_ok=True)
    entries = json.loads(lj.read_text()); urls = {e["file"]: e.get("url") for e in entries}
    for e in entries:
        dst = libs / e["file"]
        if dst.exists() and (e.get("drop") not in zipfile.ZipFile(dst).namelist() if "drop" in e else sha(dst.read_bytes()) == e["sha1"]): continue
        print("fetching", e["file"])
        if "url" in e: data = get(e["url"])
        else:
            z = zipfile.ZipFile(io.BytesIO(get(urls.get(e["inside"]) or PARENTS[e["inside"]])))
            data = next(b for b in (z.read(n) for n in z.namelist() if n.startswith("META-INF/jarjar/") and n.endswith(".jar")) if sha(b) == e["sha1"])
        if sha(data) != e["sha1"]: sys.exit("wrong checksum for " + e["file"])
        dst.write_bytes(without(data, e["drop"]) if "drop" in e else data)
    print(lj.parent.name, "ready")
