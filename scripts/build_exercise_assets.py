#!/usr/bin/env python3
"""Flowtimer v2 — Exercise asset pipeline (Phase 11).

Filters the ExerciseDB-style dataset (1,324 records, bundled with the MIT
GetFitPro reference app) down to the ~990 weighted strength exercises
(no "body weight" equipment, no "cardio" category), maps records onto the
Flowtimer exercise model and bundles local media:

  * app/src/main/assets/exercises.json          — filtered seed (EN cues only)
  * app/src/main/assets/exercises/thumb/*.jpg   — first-frame thumbnail (180 px)
  * app/src/main/assets/exercises/gif/*.gif     — animated demo for the top 30

Media source is the community jsdelivr mirror of the ExerciseDB v1 GIFs
("© Gym visual" media, see NOTICE.md). Everything is bundled locally — the
app ships without INTERNET permission.

Usage: python scripts/build_exercise_assets.py <source-exercises.json> [--skip-download]
"""
import json
import shutil
import sys
import concurrent.futures as cf
import urllib.request
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "exercises"
CACHE = ROOT / ".planning" / ".media-cache"

MEDIA_BASE = (
    "https://cdn.jsdelivr.net/gh/andresmonc/LogWell@"
    "0ba87a3bd5006b1b08fe03e69782fb858def6445/assets/exercise-gif/"
)

# The 30 most common strength movements (Bauplan §2, decision 8). Resolved by
# exact dataset name below; a missing name aborts the build so the top-30
# cannot silently degrade.
TOP30_NAMES = [
    "barbell bench press",
    "barbell incline bench press",
    "dumbbell bench press",
    "barbell full squat",
    "barbell front squat",
    "barbell deadlift",
    "barbell romanian deadlift",
    "dumbbell seated shoulder press",
    "barbell standing close grip military press",
    "dumbbell lateral raise",
    "barbell bent over row",
    "dumbbell bent over row",
    "cable seated row",
    "lever seated row",
    "lever front pulldown",
    "dumbbell shrug",
    "barbell upright row",
    "barbell curl",
    "dumbbell preacher curl",
    "cable hammer curl (with rope)",
    "cable pushdown",
    "barbell lying triceps extension",
    "lever leg extension",
    "lever lying leg curl",
    "sled 45в° leg press",
    "barbell standing calf raise",
    "barbell lunge",
    "dumbbell fly",
    "cable standing up straight crossovers",
    "dumbbell pullover",
]

BEGINNER_EQUIP = {
    "body weight", "assisted", "band", "resistance band", "stability ball",
    "bosu ball", "medicine ball", "roller", "wheel roller",
}
ADVANCED_EQUIP = {
    "olympic barbell", "ez barbell", "trap bar", "weighted", "sled machine",
    "tire", "skierg machine",
}


def title_case(s: str) -> str:
    return " ".join(w[0].upper() + w[1:] for w in s.split(" ") if w)


def map_muscle(body_part: str, target: str) -> str:
    if target.lower() == "glutes":
        return "Glutes"
    return {
        "chest": "Chest",
        "back": "Back",
        "shoulders": "Shoulders", "neck": "Shoulders",
        "upper arms": "Arms", "lower arms": "Arms",
        "upper legs": "Legs", "lower legs": "Legs",
        "waist": "Core",
    }.get(body_part, "Core")


def normalize_equipment(equip: str) -> str:
    e = equip.strip().lower()
    return "Bodyweight" if e == "body weight" else title_case(e)


def derive_level(equip: str) -> str:
    e = equip.strip().lower()
    if e in BEGINNER_EQUIP:
        return "Beginner"
    if e in ADVANCED_EQUIP:
        return "Advanced"
    return "Intermediate"


def default_reps(muscle: str) -> str:
    return "12" if muscle == "Core" else "10"


def split_cues(e: dict) -> list[str]:
    steps = e.get("instruction_steps", {}).get("en")
    if steps:
        return [s.strip() for s in steps if s.strip()]
    text = e.get("instructions", {}).get("en", "")
    out, buf, end = [], "", "."
    for ch in text:
        buf += ch
        if ch in ".!?":
            end = ch
        elif buf.strip() and end != ".":
            out.append(buf.strip()); buf = ""; end = "."
        elif ch == " " and end in ".!?":
            out.append(buf.strip()[:-1] + end); buf = ""; end = "."
    if buf.strip():
        out.append(buf.strip())
    return [c for c in out if len(c) > 3]


def main() -> None:
    src = Path(sys.argv[1])
    skip_download = "--skip-download" in sys.argv
    raw = json.loads(src.read_text(encoding="utf-8"))

    kept = [
        e for e in raw
        if e.get("equipment", "").lower() != "body weight"
        and e.get("category", "").lower() != "cardio"
    ]

    by_name = {e["name"].lower(): e for e in kept}
    top30 = []
    for name in TOP30_NAMES:
        e = by_name.get(name)
        if e is None:
            sys.exit(f"top-30 exercise not found after filter: {name!r}")
        top30.append(e)
    top30_ids = {e["id"] for e in top30}

    records = []
    for e in kept:
        muscle = map_muscle(e.get("body_part", ""), e.get("target", ""))
        records.append({
            "id": e["id"],
            "name": title_case(e["name"].replace("в°", "°")),
            "muscle": muscle,
            "equipment": normalize_equipment(e.get("equipment", "")),
            "level": derive_level(e.get("equipment", "")),
            "target": title_case(e.get("target", "") or muscle),
            "secondaryMuscles": title_case(", ".join(e.get("secondary_muscles", []))),
            "reps": default_reps(muscle),
            "mediaId": e.get("media_id"),
            "cues": split_cues(e),
            "hasGif": e["id"] in top30_ids,
        })

    if not skip_download:
        CACHE.mkdir(parents=True, exist_ok=True)
        media_ids = [r["mediaId"] for r in records if r["mediaId"]]

        def fetch(mid: str) -> tuple[str, bool]:
            dest = CACHE / f"{mid}.gif"
            if dest.exists() and dest.stat().st_size > 0:
                return mid, True
            url = MEDIA_BASE + mid + ".gif"
            for _ in range(3):
                try:
                    with urllib.request.urlopen(url, timeout=30) as resp:
                        dest.write_bytes(resp.read())
                    return mid, True
                except Exception:
                    pass
            return mid, False

        with cf.ThreadPoolExecutor(max_workers=16) as pool:
            results = dict(pool.map(fetch, media_ids))
        failed = {mid for mid, ok in results.items() if not ok}
        if failed:
            print(f"download failed for {len(failed)} media ids -> dropping mediaId")
            for r in records:
                if r["mediaId"] in failed:
                    r["mediaId"] = None
                    r["hasGif"] = False

    # Thumbnails for every exercise with a cached GIF; demo GIFs for the top 30.
    THUMB = ASSETS / "thumb"
    GIF = ASSETS / "gif"
    THUMB.mkdir(parents=True, exist_ok=True)
    GIF.mkdir(parents=True, exist_ok=True)

    thumb_count, gif_count = 0, 0
    for r in records:
        mid = r["mediaId"]
        if not mid:
            continue
        cached = CACHE / f"{mid}.gif"
        if not cached.exists():
            continue
        thumb = THUMB / f"{mid}.jpg"
        if not thumb.exists():
            with Image.open(cached) as im:
                im.seek(0)
                rgb = im.convert("RGB")
                rgb.thumbnail((180, 180), Image.LANCZOS)
                rgb.save(thumb, "JPEG", quality=80, optimize=True)
        thumb_count += 1
        if r["hasGif"]:
            dest = GIF / f"{mid}.gif"
            if not dest.exists():
                shutil.copyfile(cached, dest)
            gif_count += 1

    out = ASSETS.parent / "exercises.json"
    out.write_text(json.dumps(records, ensure_ascii=False, separators=(",", ":")),
                   encoding="utf-8")

    n = len(records)
    print(f"exercises: {n} (of {len(raw)})")
    print(f"thumbs:    {thumb_count}")
    print(f"gifs:      {gif_count}")
    print(f"json:      {out.stat().st_size / 1024:.0f} KiB")
    print(f"thumb dir: {sum(f.stat().st_size for f in THUMB.iterdir()) / 1024 / 1024:.1f} MiB")
    print(f"gif dir:   {sum(f.stat().st_size for f in GIF.iterdir()) / 1024 / 1024:.1f} MiB")


if __name__ == "__main__":
    main()
