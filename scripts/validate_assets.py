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
assert len(lib) == 19
paths = [x["illustration"] for x in lib.values()] + [w["poster"] for w in p["weeks"]] + ["reference/overview.svg"]
assert len(set(paths)) == 28
for path in paths:
    assert (root / path).is_file(), path
    if path.endswith(".svg"):
        assert ET.parse(root / path).getroot().tag.endswith("}svg"), path
    else:
        assert path in {e["animation"] for e in lib.values()}, path
assert sum(path.endswith(".svg") for path in paths) == 22
games = p["coordination_games"]
assert [(g["exercise_id"], g["amount"], g["unit"], g["per_side"]) for g in games] == [
    ("balance_wall",10,"seconds",True), ("march",20,"seconds",False),
    ("cross_knee",4,"reps",True), ("shadow_box",15,"seconds",False),
    ("calf_raise",6,"reps",False), ("arm_circles",6,"reps",False),
    ("heel_to_toe",10,"reps",False), ("side_steps",5,"reps",True),
    ("soft_hops",5,"reps",False), ("w_raise",6,"reps",False),
    ("imaginary_rope",15,"seconds",False)]
assert len({g["exercise_id"] for g in games}) == len(games)
planned = p["warmup"] + p["cardio_exercises"] + [d for w in p["weeks"] for d in w["strength_exercises"]]
new_ids = {"balance_wall","heel_to_toe","side_steps","soft_hops","w_raise","imaginary_rope"}
assert not any(d["exercise_id"] in new_ids for d in planned)
assert new_ids <= {d["exercise_id"] for d in games}
for dose in planned + games:
    assert dose["exercise_id"] in lib and dose["amount"] > 0 and dose["unit"] in ("seconds","reps")
print("OK: 56 dates, 24 strength, 8 cardio, 22 SVG assets, valid exercise references")

# Check animated media without an extra dependency: walk GIF blocks and delays.
def gif_delays(data):
    assert data[:6] in (b"GIF87a", b"GIF89a")
    packed = data[10]
    pos = 13 + (3 * (2 ** ((packed & 7) + 1)) if packed & 128 else 0)
    delays = []
    pending = None
    def subblocks(i):
        while data[i]:
            i += 1 + data[i]
        return i + 1
    while pos < len(data):
        tag = data[pos]
        pos += 1
        if tag == 0x3B:
            break
        if tag == 0x21:
            label = data[pos]
            pos += 1
            if label == 0xF9:
                assert data[pos] == 4
                pending = int.from_bytes(data[pos+2:pos+4], "little") * 10
            pos = subblocks(pos)
        elif tag == 0x2C:
            packed = data[pos+8]
            pos += 9
            if packed & 128:
                pos += 3 * (2 ** ((packed & 7) + 1))
            pos += 1
            pos = subblocks(pos)
            delays.append(pending)
            pending = None
        else:
            raise AssertionError(f"Unknown GIF tag {tag:#x}")
    return delays

assert p["animation_speed"] == .25
assert len(lib) == 19
gif_paths = set()
for key, e in lib.items():
    assert e["animation_speed"] == .25, key
    assert e["animation_style"] == "cartoon_gif", key
    assert not e.get("animation_frames"), key
    path = e["animation"]
    assert path == f"assets/animations/{key}.gif", key
    assert path not in gif_paths, path
    gif_paths.add(path)
    data = (root / path).read_bytes()
    delays = gif_delays(data)
    assert len(delays) == 4 and all(d == e["animation_frame_ms"] for d in delays), (key, delays)
    assert 600 <= e["animation_frame_ms"] <= 720, key
    assert b"NETSCAPE2.0\x03\x01\x00\x00\x00" in data, (key, "not looping")
assert len(gif_paths) == 19
print("OK: 19 original cartoon GIFs, four frames each, quarter speed, infinite loop; no SVG animation fallback")
