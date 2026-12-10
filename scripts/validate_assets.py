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
for e in lib.values():
    assert e["animation_speed"] == .25
    if "animation" in e:
        delays = gif_delays((root / e["animation"]).read_bytes())
        assert len(delays) == 4 and all(d == e["animation_frame_ms"] for d in delays), (e["id"], delays)
    else:
        assert len(e["animation_frames"]) == 4 and e["animation_frame_ms"] == 680
        for path in e["animation_frames"]:
            assert ET.parse(root / path).getroot().tag.endswith("}svg"), path
assert sum("animation" in e for e in lib.values()) == 11
print("OK: 13 motion demos, 11 GIFs at quarter speed, 2 vector fallbacks")
