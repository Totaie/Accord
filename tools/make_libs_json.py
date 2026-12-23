"""Rewrites every mods/*/libs.json from the jars in its libs/ folder (maintainer tool; needs the original jars)."""
import hashlib, json, pathlib, urllib.request
root = pathlib.Path(__file__).resolve().parent.parent
UA = {"User-Agent": "accord-tools/1.0", "Content-Type": "application/json"}
# These sit inside another mod's jar.
INSIDE = {"ponder.jar": ("create-1.21.1-6.0.10.jar", "META-INF/jarjar/", "onder"),
          "simulated-1.3.3.jar": ("create-aeronautics-bundled-1.21.1-1.3.3.jar", "META-INF/jarjar/", "imulated"),
          "sable-companion-common-1.21.1-1.6.0.jar": ("sable-neoforge-1.21.1-2.0.7.jar", "META-INF/jarjar/", "companion")}
for libs in sorted(root.glob("mods/*/libs")):
    out, sha = [], {}
    for j in sorted(libs.glob("*.jar")):
        sha[hashlib.sha1(j.read_bytes()).hexdigest()] = j.name
    req = urllib.request.Request("https://api.modrinth.com/v2/version_files", headers=UA,
                                 data=json.dumps({"hashes": list(sha), "algorithm": "sha1"}).encode())
    found = json.load(urllib.request.urlopen(req, timeout=60))
    for h, name in sha.items():
        hit = next((f for f in found.get(h, {}).get("files", []) if f["hashes"]["sha1"] == h), None)
        e = {"file": name, "sha1": h}
        if hit: e["url"] = hit["url"]
        elif name in INSIDE: e["inside"] = INSIDE[name][0]
        else: print("no source:", libs.parent.name, name)
        if name.startswith("cosmonautics"): e["drop"] = "META-INF/services/com.sun.source.util.Plugin"
        out.append(e)
    (libs.parent / "libs.json").write_text(json.dumps(out, indent=1) + "\n")
    print(libs.parent.name, len(out))
