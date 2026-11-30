"""Repeat the complete stopped shard, retaining its original failure evidence."""

from pathlib import Path
import hashlib
import json
import re
import shutil

import run_suite as runner

root = Path(__file__).resolve().parent
recorded_hashes = json.loads((root / "apks.json").read_text())
assert {str(p): hashlib.sha256(p.read_bytes()).hexdigest() for p in runner.APKS} == recorded_hashes
archive = root / "stopped-shard0"
archive.mkdir(exist_ok=False)
for name in ["emulator-5554-suite.txt", "TEST-emulator-5554.xml"]:
    shutil.move(str(root / name), archive / name)

repeated = runner.shard((0, "emulator-5554"))
other_output = (root / "emulator-5556-suite.txt").read_text()
other_records = runner.statuses(other_output)
assert other_records and all(code == 0 for _, _, code in other_records)
assert re.search(rf"^OK \({len(other_records)} tests\)$", other_output, re.MULTILINE)
other = {(cls, method) for cls, method, _ in other_records}
expected = {(cls, method) for cls, method, _ in runner.statuses(
    (root / "emulator-5554-discovery.txt").read_text())}
assert not repeated & other
assert repeated | other == expected
report = {"discovered": len(expected), "passed": len(repeated) + len(other),
          "failures": 0, "errors": 0, "skipped": 0, "duplicateTests": 0,
          "shards": {"emulator-5554": len(repeated), "emulator-5556": len(other)},
          "execution": "Complete shard 0 repeated after isolated integrated journey passed; complete passing shard 1 retained. APK hashes unchanged.",
          "tests": sorted(f"{cls}#{method}" for cls, method in expected)}
(root / "result.json").write_text(json.dumps(report, indent=2))
print(json.dumps({key: value for key, value in report.items() if key != "tests"}), flush=True)
