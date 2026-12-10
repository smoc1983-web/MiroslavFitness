import json
from pathlib import Path
from datetime import date, timedelta
from xml.etree import ElementTree as ET

root = Path(__file__).resolve().parents[1]
p = json.loads((root / "program.json").read_text(encoding="utf-8"))
days = [d for w in p["weeks"] for d in w["days"]]
assert len(p["weeks"]) == 8 and len(days) == 56
start = date.fromisoformat(p["start_date"])
assert [d["date"] for d in days] == [(start + timedelta(days=i)).isoformat() for i in range(56)]
assert sum(d["type"] == "strength" for d in days) == 24
assert sum(d["type"] == "cardio" for d in days) == 8
assert not any(a["type"] == b["type"] == "strength" for a,b in zip(days,days[1:]))
lib = p["exercise_library"]
assert len(lib) == 13
paths = [x["illustration"] for x in lib.values()] + [w["poster"] for w in p["weeks"]] + ["reference/overview.svg"]
assert len(set(paths)) == 22
for path in paths:
    assert (root / path).is_file(), path
    assert ET.parse(root / path).getroot().tag.endswith("}svg"), path
for dose in p["warmup"] + p["cardio_exercises"] + [d for w in p["weeks"] for d in w["strength_exercises"]]:
    assert dose["exercise_id"] in lib and dose["amount"] > 0 and dose["unit"] in ("seconds","reps")
print("OK: 56 dates, 24 strength, 8 cardio, 22 SVG assets, valid exercise references")
