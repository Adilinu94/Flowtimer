# -*- coding: utf-8 -*-
"""Lens 1/2/13: Vollstaendigkeitspruefung des Umbau-Dokuments gegen die echten Dateilisten."""
import os
import re
import subprocess

P = r"G:\AI Agentur\Flowtimer\docs\UMBAUPLAN_BLUETOOTH_WIEDERHOLUNGSZAEHLUNG_FUSION_2026-10-16.md"
doc = open(P, encoding="utf-8").read()
FUSION = r"G:\AI Agentur\Fusion"
FLOW = r"G:\AI Agentur\Flowtimer"


def fusion_files(prefix):
    out = subprocess.check_output(
        ["git", "-C", FUSION, "ls-files", prefix], text=True, encoding="utf-8"
    )
    return [f for f in out.split("\n") if f.strip()]


def flow_files(prefix):
    out = subprocess.check_output(
        ["git", "-C", FLOW, "ls-files", prefix], text=True, encoding="utf-8"
    )
    return [f for f in out.split("\n") if f.strip()]


print("=" * 78)
print("LENS 1 — Dateivollstaendigkeit")
print("=" * 78)

groups = {
    "Fusion domain/sensor (Hauptcode)": ("domain/sensor/src/main/kotlin/", ".kt", True),
    "Fusion domain/sensor (Tests)": ("domain/sensor/src/test/kotlin/", ".kt", True),
    "Fusion data/sensor (Hauptcode)": ("data/sensor/src/main/kotlin/", ".kt", True),
    "Fusion data/sensor (Tests)": ("data/sensor/src/test/kotlin/", ".kt", True),
    "Fusion feature/workout (Hauptcode)": ("feature/workout/src/main/kotlin/", ".kt", False),
    "Fusion core/common": ("core/common/src/main/kotlin/", ".kt", False),
}

for label, (prefix, ext, only_sensor) in groups.items():
    files = fusion_files(prefix)
    if only_sensor:
        files = [f for f in files if "/sensor/" in f]
    missing = []
    for f in files:
        base = os.path.basename(f)[:-len(ext)]
        # Dateiname im Dokument genannt? (Tabelle oder Anhang oder Belegregister)
        if base not in doc:
            missing.append(f)
    print(f"\n{label}: {len(files)} Dateien, nicht im Dokument genannt: {len(missing)}")
    for m in missing:
        print("   FEHLT:", m)

print()
print("=" * 78)
print("LENS 1b — Flowtimer-Zielbestand")
print("=" * 78)

ft = flow_files("app/src/main/java/com/flowtimer/app/")
missing = [f for f in ft if os.path.basename(f)[:-3] not in doc]
print(f"Flowtimer app/main: {len(ft)} Dateien, nicht genannt: {len(missing)}")
for m in missing:
    print("   FEHLT:", m)

ft2 = flow_files("app/src/test/") + flow_files("app/src/androidTest/")
missing2 = [f for f in ft2 if os.path.basename(f)[:-3] not in doc]
print(f"Flowtimer Tests: {len(ft2)} Dateien, nicht genannt: {len(missing2)}")
for m in missing2:
    print("   FEHLT:", m)

print()
print("=" * 78)
print("LENS 2 — Funktionsaudit: hat jede Inventar-Zeile eine Anpassungsspalte?")
print("=" * 78)
i = doc.index("## Quellen- und Funktionsinventar")
j = doc.index("## Blocker und offene Nachweise")
inv = doc[i:j]
rows = [l for l in inv.split("\r\n") if l.startswith("| F-")]
bad = []
for l in rows:
    c = [x.strip() for x in l.split("|")]
    # letzte nicht-leere Zelle = Uebernahme-Spalte
    if len(c) < 3 or not c[-2]:
        bad.append(l[:80])
print(f"Inventarzeilen: {len(rows)}, ohne Entscheidung: {len(bad)}")
for b in bad:
    print("   OHNE ENTSCHEIDUNG:", b)

print()
print("=" * 78)
print("LENS 13 — Widerspruch: Matrix-Entscheidung vs. Inventar-Entscheidung")
print("=" * 78)
i = doc.index("## \u00dcbernahmematrix")
j = doc.index("## Zielarchitektur")
mat = doc[i:j]
mrows = {}
for l in mat.split("\r\n"):
    if l.startswith("| F-"):
        c = [x.strip() for x in l.split("|")]
        if len(c) >= 5:
            mrows.setdefault(c[1], []).append(c[2].strip("* "))
irows = {}
for l in rows:
    c = [x.strip() for x in l.split("|")]
    if len(c) >= 3:
        irows.setdefault(c[1], []).append(c[-2].strip("* "))
mismatch = []
for k, v in mrows.items():
    if k not in irows:
        continue
    mv = v[0]
    for iv in irows[k]:
        # gleiche Grundrichtung pruefen
        same = (mv.startswith("anpassen") and iv.startswith("anpassen")) or \
               (mv.startswith("übernehmen") and iv.startswith("übernehmen")) or \
               (mv.startswith("ersetzen") and iv.startswith("ersetzen")) or \
               (mv.startswith("nicht übernehmen") and iv.startswith("nicht übernehmen"))
        if not same:
            mismatch.append((k, iv, mv))
print(f"Abweichungen Matrix vs. Inventar: {len(mismatch)}")
for k, iv, mv in mismatch:
    print(f"   {k}: Inventar='{iv}' Matrix='{mv}'")
