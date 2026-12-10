#!/usr/bin/env python3
"""
Builds app/src/main/assets/exercise_library.json from the open "free-exercise-db" dataset
(https://github.com/yuhonas/free-exercise-db, Unlicense / public domain, JSON text only - no images).

    python tools/build_exercise_library.py path/to/exercises.json

The dataset's vocabulary is translated to IronLog's: its single "shoulders" muscle becomes front / side / rear
delts (from the exercise name), "other" / missing equipment is inferred, stretches and cardio become timed
exercises, and anything that duplicates one of the curated exercises in ExerciseSeed.kt is dropped (the curated
ones have hand-written instructions and a demo animation). The demo animation itself is chosen at runtime by
AnimationMatcher, so improving the animations never requires regenerating this file.
"""
import json
import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SEED = ROOT / "app/src/main/java/com/naryzach/ironlog/data/ExerciseSeed.kt"
OUT = ROOT / "app/src/main/assets/exercise_library.json"

# ---- vocabulary mapping -----------------------------------------------------------------------------------------
DIRECT_MUSCLES = {
    "quadriceps": "QUADS", "hamstrings": "HAMSTRINGS", "glutes": "GLUTES", "calves": "CALVES",
    "adductors": "ADDUCTORS", "abductors": "ABDUCTORS", "chest": "CHEST", "lats": "LATS",
    "middle back": "UPPER_BACK", "lower back": "LOWER_BACK", "traps": "TRAPS", "biceps": "BICEPS",
    "triceps": "TRICEPS", "forearms": "FOREARMS", "abdominals": "ABS",
    "neck": "TRAPS",  # there is no neck muscle on the body chart
}
OBLIQUE_NAME = re.compile(r"oblique|twist|side bend|wood ?chop|windmill|russian|bicycle|cross.?body|side plank|side crunch|side jackknife|reverse crunch.*twist")
REAR_NAME = re.compile(r"rear|reverse fl|reverse pec|face pull|bent.?over (lateral|raise|dumbbell fl)|back fl|bent.?over.*fl[yi]e|reverse machine")
SIDE_NAME = re.compile(r"lateral|side raise|upright row|side lateral")
FRONT_NAME = re.compile(r"front raise|front plate|front dumbbell|front cable raise|anterior deltoid")
PULLING_PRIMARY = {"lats", "middle back", "traps", "biceps", "lower back"}

BAR_NAME = re.compile(r"smith")
TRAP_NAME = re.compile(r"trap bar|hex bar")
BODYWEIGHT_NAME = re.compile(
    r"pull.?up|chin|dip|push.?up|muscle.?up|jump|hop|stretch|crawl|sprint|skip|hang|inverted row|bound|"
    r"mountain climber|burpee|sit.?up|crunch|bridge|plank|lunge|squat|raise|circle|drill|bike|bicycl|swing arms|leg pull|kick"
)
MACHINE_CARDIO = re.compile(r"treadmill|bike|bicycl|elliptical|stair|rowing, stationary|step mill|stationary")
DURATION_NAME = re.compile(r"\bplank\b|isometric|wall sit|\bhold\b|dead hang|hanging stationary|l-sit|bridge hold")

OTHER_FIRST = re.compile(
    r"sled|stone|keg|\blog\b|tire|yoke|rickshaw|circus|axle|car deadlift|chain|farmer|battl|conan|sandbag|"
    r"medicine|\bball\b|bosu|balance board|foam|smr\b|roller|wheel|heavy bag|cone"
)
BAND_NAME = re.compile(r"\bbands?\b")

# Exercises the dataset lists without instructions.
MANUAL_STEPS = {
    "Push Press": (
        ["Stand with the bar racked on your front shoulders, feet shoulder-width apart and elbows slightly forward.",
         "Dip a few inches by bending your knees, keeping your torso upright.",
         "Drive up explosively through your legs and use that momentum to press the bar overhead to lockout.",
         "Lower the bar back to your shoulders under control, absorbing it with your knees."],
        "The legs start the movement; the arms finish it.",
    ),
    "One-Arm Kettlebell Swings": (
        ["Stand with feet a little wider than your shoulders and the kettlebell on the floor in front of you.",
         "Hinge at the hips, grip the bell with one hand and hike it back between your legs.",
         "Snap your hips forward to swing the bell up to chest height.",
         "Let it fall back and hinge to absorb it. Switch hands halfway through the set."],
        "It is a hip hinge, not a squat or a front raise.",
    ),
    "Side Bridge": (
        ["Lie on your side and prop yourself up on one forearm, elbow under your shoulder.",
         "Lift your hips so your body forms a straight line from head to feet.",
         "Hold, breathing steadily, then switch sides."],
        "Log each side as its own set.",
    ),
    "Side Jackknife": (
        ["Lie on your side with your legs straight and your top hand behind your head.",
         "Lift your legs and your upper body at the same time so they fold toward each other.",
         "Lower with control and repeat, then switch sides."],
        "",
    ),
    "Iron Cross": (
        ["Stand holding a light dumbbell in each hand at your sides.",
         "Raise your arms out to the sides until they are level with your shoulders, then lower them.",
         "Keep your torso still and your elbows slightly bent."],
        "Use light weights; this is a lateral raise variation.",
    ),
}

EQUIPMENT_MAP = {
    "barbell": "BARBELL", "dumbbell": "DUMBBELL", "cable": "CABLE", "machine": "MACHINE",
    "kettlebells": "KETTLEBELL", "bands": "BAND", "body only": "BODYWEIGHT", "e-z curl bar": "EZ_BAR",
    "medicine ball": "OTHER", "exercise ball": "OTHER", "foam roll": "OTHER",
}

# ---- name normalization (same idea as ExerciseMatcher.core in the app) --------------------------------------------
EQUIP_WORDS = {"barbell", "bb", "dumbbell", "dumbell", "db", "cable", "machine", "smith", "ez", "kettlebell",
               "bodyweight", "band", "trap", "hex"}
NOISE = {"the", "a", "an", "with", "bar", "weighted", "assisted", "on", "of", "and", "straight", "rope", "bent", "over"}


def singular(w):
    return w[:-1] if len(w) > 3 and w.endswith("s") and not w.endswith("ss") else w


def core(name):
    t = [singular(x) for x in re.split(r"[^a-z]+", name.lower().replace("-", "")) if x]
    if "squat" in t:
        t = [x for x in t if x != "back"]
    if "curl" in t:
        t = [x for x in t if x not in ("bicep", "biceps")]
    out = {x for x in t if x not in EQUIP_WORDS and x not in NOISE}
    # "Squat with Bands" is its own exercise, not a duplicate of "Squat"
    if "band" in t:
        out.add("with-band")
    return frozenset(out)


def clean_name(name):
    n = re.sub(r"\s*-\s*Medium Grip\b", "", name.strip(), flags=re.I)
    n = re.sub(r"\s+", " ", n)
    return n.strip()


def slug(text):
    return re.sub(r"[^a-z0-9]+", "_", text.lower()).strip("_")


# ---- mapping functions --------------------------------------------------------------------------------------------
def equipment_for(x, name):
    n = name.lower()
    if BAR_NAME.search(n):
        return "SMITH"
    if TRAP_NAME.search(n):
        return "TRAP_BAR"
    eq = x.get("equipment")
    if BAND_NAME.search(n) and eq in (None, "other", "bands"):
        return "BAND"
    if eq in EQUIPMENT_MAP:
        return EQUIPMENT_MAP[eq]
    if x["category"] == "cardio":
        return "MACHINE" if MACHINE_CARDIO.search(n) else "BODYWEIGHT"
    if eq is None:
        return "BODYWEIGHT"
    # "other"
    if OTHER_FIRST.search(n):
        return "OTHER"
    if x["category"] == "stretching" or BODYWEIGHT_NAME.search(n):
        return "BODYWEIGHT"
    return "OTHER"


def track_for(x, name, equipment):
    if x["category"] in ("stretching", "cardio") or DURATION_NAME.search(name.lower()):
        return "DURATION"
    if equipment == "BODYWEIGHT":
        return "BODYWEIGHT_REPS"
    return "WEIGHT_REPS"


def shoulder_muscles(name, role, primary_raw):
    n = name.lower()
    if REAR_NAME.search(n):
        return ["REAR_DELTS"]
    if SIDE_NAME.search(n):
        return ["SIDE_DELTS"]
    if FRONT_NAME.search(n):
        return ["FRONT_DELTS"]
    if role == "secondary":
        return ["REAR_DELTS"] if PULLING_PRIMARY & set(primary_raw) else ["FRONT_DELTS"]
    return ["FRONT_DELTS", "SIDE_DELTS"]


def map_muscles(name, raw_primary, raw_secondary):
    def conv(items, role):
        out = []
        for m in items:
            if m == "shoulders":
                out += shoulder_muscles(name, role, raw_primary)
            elif m in DIRECT_MUSCLES:
                out.append(DIRECT_MUSCLES[m])
                if m == "abdominals" and OBLIQUE_NAME.search(name.lower()):
                    out.append("OBLIQUES")
        seen = []
        for m in out:
            if m not in seen:
                seen.append(m)
        return seen

    primary = conv(raw_primary, "primary")
    secondary = [m for m in conv(raw_secondary, "secondary") if m not in primary]
    if not primary and secondary:
        primary, secondary = secondary[:1], secondary[1:]
    return primary, secondary


def split_steps(instructions):
    steps, tips = [], []
    for line in instructions:
        line = re.sub(r"\btowards\b", "toward", line)  # the source data uses the British form
        parts = re.split(r"\s*Tip:\s*", line.strip())
        head = parts[0].strip()
        if head:
            steps.append(head)
        tips += [p.strip() for p in parts[1:] if p.strip()]
    return steps, " ".join(tips)


def curated():
    """(id, name, equipment) of the hand-written exercises in ExerciseSeed.kt."""
    text = SEED.read_text(encoding="utf-8")
    return re.findall(r'^\s+ex\("([a-z0-9_]+)", "([^"]+)", ([A-Z_]+)', text, flags=re.M)


def main(src):
    data = json.loads(Path(src).read_text(encoding="utf-8"))
    cur = curated()
    cur_keys = {(core(name), eq) for _, name, eq in cur}
    seen = set()
    out, dropped_dupes, skipped_empty = [], [], []
    ids = set()

    for x in sorted(data, key=lambda e: e["name"].lower()):
        name = clean_name(x["name"])
        equipment = equipment_for(x, name)
        key = (core(name), equipment)
        if key in cur_keys:
            dropped_dupes.append(f"{name}  ==  curated")
            continue
        if key in seen:
            dropped_dupes.append(f"{name}  ==  another dataset entry")
            continue
        seen.add(key)

        # Same name as a curated exercise but different equipment (the dataset's kettlebell "Goblet Squat" next to our
        # dumbbell one): keep it, but say which it is so the list never shows two identical rows. An E-Z bar curl the
        # dataset files under plain barbell is the curated exercise again, so it is dropped.
        same_name = [ceq for _, cname, ceq in cur if cname.lower() == name.lower()]
        if same_name:
            if equipment == "BARBELL" and "EZ_BAR" in same_name and re.search(r"e-?z[ -]?(curl )?bar", " ".join(x.get("instructions") or []).lower()):
                dropped_dupes.append(f"{name}  ==  curated (E-Z bar)")
                continue
            name = f"{name} ({equipment.replace('_', ' ').title()})"

        steps, tips = split_steps(x.get("instructions") or [])
        if not steps and name in MANUAL_STEPS:
            steps, tips = MANUAL_STEPS[name]
        primary, secondary = map_muscles(name, x.get("primaryMuscles") or [], x.get("secondaryMuscles") or [])
        if not steps or not primary:
            skipped_empty.append(f"{name} (steps={len(steps)}, primary={primary})")
            continue

        eid = "x_" + slug(x["id"])
        assert eid not in ids, eid
        ids.add(eid)
        out.append({
            "id": eid,
            "name": name,
            "equipment": equipment,
            "track": track_for(x, name, equipment),
            "primary": primary,
            "secondary": secondary,
            "steps": steps,
            "tips": tips,
            "category": x["category"],
            "level": x.get("level") or "",
        })

    OUT.parent.mkdir(parents=True, exist_ok=True)
    # one exercise per line keeps the file diff-friendly without the bulk of indentation
    body = ",\n".join("  " + json.dumps(e, ensure_ascii=False, separators=(",", ":")) for e in out)
    OUT.write_text('{"source":"free-exercise-db (Unlicense / public domain)","exercises":[\n' + body + "\n]}\n", encoding="utf-8")

    print(f"dataset entries: {len(data)}   written: {len(out)}   curated: {len(cur)}")
    print(f"dropped as duplicates: {len(dropped_dupes)}   skipped (no steps / no muscle): {len(skipped_empty)}")
    print("equipment:", dict(Counter(e["equipment"] for e in out)))
    print("track:", dict(Counter(e["track"] for e in out)))
    print("category:", dict(Counter(e["category"] for e in out)))
    print("\nduplicates dropped:\n  " + "\n  ".join(dropped_dupes[:60]))
    if skipped_empty:
        print("\nskipped:\n  " + "\n  ".join(skipped_empty))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
