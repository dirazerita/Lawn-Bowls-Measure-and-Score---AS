"""Prints the licence that each library in the version catalog states in its POM. Runs on CI, where Google Maven is reachable."""
import re
import tomllib
import urllib.request
import xml.etree.ElementTree as ET

REPOS = ["https://dl.google.com/dl/android/maven2/", "https://repo.maven.apache.org/maven2/"]
cat = tomllib.load(open("gradle/libs.versions.toml", "rb"))


def pom(group, name, version):
    for r in REPOS:
        try:
            text = urllib.request.urlopen(f"{r}{group.replace('.', '/')}/{name}/{version}/{name}-{version}.pom", timeout=30).read().decode()
            return ET.fromstring(re.sub(r'\sxmlns="[^"]+"', "", text, count=1))
        except Exception:
            continue
    return None


managed = {}
for bom in ("compose-bom", "firebase-bom"):
    b = cat["libraries"][bom]
    g, n = b["module"].split(":")
    for d in pom(g, n, cat["versions"][b["version"]["ref"]]).iter("dependency"):
        managed[d.findtext("groupId") + ":" + d.findtext("artifactId")] = d.findtext("version")

for lib in cat["libraries"].values():
    g, n = lib["module"].split(":")
    v = lib.get("version")
    v = cat["versions"][v["ref"]] if isinstance(v, dict) else v or managed.get(lib["module"])
    p = pom(g, n, v)
    names = [x.findtext("name") for x in p.iter("license")] if p is not None else ["POM not found"]
    print("LIC", lib["module"], v, " / ".join(names) or "no licence in POM", sep=" | ")
