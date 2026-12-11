import hashlib
import json
import re
import sys
from pathlib import Path

badging, apk, output = map(Path, sys.argv[1:])
match = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging.read_text())
assert match, "Missing package details"
package, code, version = match.groups()
assert package == "com.miroslavfitness.app"
assert int(code) > 0 and re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version)
data = dict(schema=1, package=package, versionCode=int(code), versionName=version,
            sha256=hashlib.sha256(apk.read_bytes()).hexdigest(),
            certificateSha256="b8e291990ef478e92a5fea76ee4d063936d11f491ae8bd0b321065d61c09f422",
            apkUrl=f"https://github.com/smoc1983-web/MiroslavFitness/releases/download/v{version}/MiroslavFitness.apk")
output.write_text(json.dumps(data, indent=2) + "\n")
print("Verified update metadata:", version, code)
