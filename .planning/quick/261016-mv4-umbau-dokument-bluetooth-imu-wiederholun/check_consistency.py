# -*- coding: utf-8 -*-
"""Konsistenzpruefung des Umbau-Dokuments (Les 14, Lens 14)."""
import re
import sys

P = r"G:\AI Agentur\Flowtimer\docs\UMBAUPLAN_BLUETOOTH_WIEDERHOLUNGSZAEHLUNG_FUSION_2026-10-16.md"
doc = open(P, encoding="utf-8").read()
NL = "\r\n" if "\r\n" in doc else "\n"

HEADINGS = re.findall(r"(?m)^## (.+)$", doc)


def sect(name, nxt):
    i = doc.index("## " + name + NL)
    j = doc.index("## " + nxt + NL)
    assert j > i, (name, nxt)
    return doc[i:j]


def ids(sec, prefix):
    out = set()
    for line in sec.split(NL):
        if line.startswith("| " + prefix):
            c = [x.strip() for x in line.split("|")]
            if len(c) > 1 and c[1]:
                out.add(c[1].strip("* "))
    return out


inv = ids(sect("Quellen- und Funktionsinventar", "Blocker und offene Nachweise"), "F-")
mat = ids(sect("Übernahmematrix", "Zielarchitektur und Verträge"), "F-")
tp = ids(sect("Testplan und Zuverlässigkeitsmessung", "Abnahme und Freigabegrenzen"), "TP-")
blk = ids(sect("Blocker und offene Nachweise", "Übernahmematrix"), "B-")
tp_ref = set(re.findall(r"\bTP-\d+\.\d+\b", doc))
b_ref = set(re.findall(r"\bB-(?:Code-)?\d+\b", doc))
inv_ref = set(re.findall(r"\bF-\d\.\d+\b", doc))

print("LENS-14 / Innere Konsistenz")
print("  Inventar-IDs      :", len(inv))
print("  Matrix-IDs        :", len(mat))
print("  TP definiert      :", len(tp))
print("  B-IDs definiert   :", len(blk))
print("  Überschriften     :", len(HEADINGS))
print()
print("  Inventar ohne Matrixzeile :", sorted(inv - mat))
print("  Matrix ohne Inventar      :", sorted(mat - inv))
print("  TP referenziert ohne Def :", sorted(tp_ref - tp))
print("  TP definiert ohne Ref    :", sorted(tp_ref and tp - tp_ref))
print("  B referenziert ohne Def  :", sorted(b_ref - blk))
print("  B definiert ohne Ref     :", sorted(blk - b_ref))
print("  F-ID im Text ohne Matrix  :", sorted(inv_ref - mat))
print()

# Anhang-Reihenfolge
order = [h for h in HEADINGS if h.startswith("Anhang")]
print("  Anhang-Reihenfolge:", order)
ok_order = order == sorted(order, key=lambda h: h.split()[1])
print("  Anhang alphabetisch:", ok_order)
print()

# Pflichtaussagen
required = [
    "Keine hardwareperfekte Erkennung zugesichert.",
    "Telefon-Ablegen/Aufheben und BLE-Wiederholungszählung bleiben getrennte Steuerungswege.",
    "Vorhandene schmutzige UI-Dateien sind Nutzerarbeit und bleiben unverändert.",
    "Dies ist Dokumentationsvalidierung, keine Funktions- oder Hardwareverifikation.",
]
for r in required:
    print(f"  Pflichtaussage vorhanden: {r in doc}  | {r[:60]}")

# Kein Platzhalter-Rauschen
for bad in ["TODO", "TBD", "XXX", "FIXME", "Platzhalter", "Lorem"]:
    n = doc.count(bad)
    if n:
        print(f"  WARNUNG: '{bad}' {n}x")
print("  Platzhalterprüfung fertig")
