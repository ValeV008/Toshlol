"""Run every discovered Android test across the two user-authorized API 29 devices.

Run from the repository root after assembling both debug APKs.
"""

from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import hashlib
import json
import re
import subprocess
import xml.etree.ElementTree as ET

OUTPUT = Path(__file__).resolve().parent
RUNNER = "com.toshlol.finance.test/androidx.test.runner.AndroidJUnitRunner"
DEVICES = ["emulator-5554", "emulator-5556"]
APKS = [Path("app/build/outputs/apk/debug/app-debug.apk"),
        Path("app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk")]


def adb(serial, arguments, name, timeout=180):
    command = ["adb", "-s", serial, *arguments]
    destination = OUTPUT / f"{serial}-{name}.txt"
    with destination.open("w", encoding="utf-8") as stream:
        stream.write("COMMAND: " + subprocess.list2cmdline(command) + "\n")
        stream.flush()
        subprocess.run(command, stdout=stream, stderr=subprocess.STDOUT,
                       check=True, timeout=timeout)
    return destination.read_text(encoding="utf-8").split("\n", 1)[1]


def statuses(output):
    current = {}
    result = []
    for line in output.splitlines():
        if line.startswith("INSTRUMENTATION_STATUS: "):
            key, _, value = line.removeprefix("INSTRUMENTATION_STATUS: ").partition("=")
            current[key] = value
        elif line.startswith("INSTRUMENTATION_STATUS_CODE: "):
            code = int(line.split(": ")[1])
            if code != 1 and "class" in current and "test" in current:
                result.append((current["class"], current["test"], code))
            current = {}
    return result


def install(serial):
    assert adb(serial, ["shell", "getprop", "ro.build.version.sdk"], "api").strip() == "29"
    adb(serial, ["shell", "getprop"], "device")
    for index, apk in enumerate(APKS):
        adb(serial, ["install", "-r", str(apk)], f"install-{index}")
    adb(serial, ["shell", "input", "keyevent", "KEYCODE_WAKEUP"], "wake")
    adb(serial, ["shell", "wm", "dismiss-keyguard"], "unlock")


def shard(item):
    index, serial = item
    print(f"{serial}: starting shard {index}", flush=True)
    output = adb(serial, ["shell", "am", "instrument", "-w", "-r",
                          "-e", "numShards", "2", "-e", "shardIndex", str(index),
                          RUNNER], "suite", timeout=3600)
    records = statuses(output)
    suite = ET.Element("testsuite", name=f"Android10-shard-{index}", tests=str(len(records)),
                       failures=str(sum(code != 0 for _, _, code in records)), errors="0", skipped="0")
    for cls, method, code in records:
        case = ET.SubElement(suite, "testcase", classname=cls, name=method)
        if code != 0:
            ET.SubElement(case, "failure", message=f"Instrumentation status {code}").text = output
    ET.ElementTree(suite).write(OUTPUT / f"TEST-{serial}.xml", encoding="utf-8", xml_declaration=True)
    assert records and all(code == 0 for _, _, code in records), f"Failed shard: {serial}"
    assert re.search(rf"^OK \({len(records)} tests?\)$", output, re.MULTILINE), serial
    print(f"{serial}: passed {len(records)} tests", flush=True)
    return {(cls, method) for cls, method, _ in records}


if __name__ == "__main__":
    (OUTPUT / "apks.json").write_text(json.dumps({str(p): hashlib.sha256(p.read_bytes()).hexdigest()
                                               for p in APKS}, indent=2))
    with ThreadPoolExecutor(max_workers=2) as pool:
        list(pool.map(install, DEVICES))
    focused = adb(DEVICES[0], ["shell", "am", "instrument", "-w", "-r", "-e", "class",
                  "com.toshlol.personalfinance.AppDatabaseTest#persistTransactionAndPreserveIdentityAndCreationTimeWhenEdited",
                  RUNNER], "timestamp-focused")
    assert "OK (1 test)" in focused and all(code == 0 for _, _, code in statuses(focused))
    discovery = adb(DEVICES[0], ["shell", "am", "instrument", "-w", "-r", "-e", "log", "true",
                                RUNNER], "discovery")
    expected = {(cls, method) for cls, method, _ in statuses(discovery)}
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(shard, enumerate(DEVICES)))
    assert not results[0] & results[1], "Duplicate test coverage"
    assert set.union(*results) == expected, "Missing or unexpected test coverage"
    report = {"discovered": len(expected), "passed": sum(map(len, results)),
              "failures": 0, "errors": 0, "skipped": 0, "duplicateTests": 0,
              "shards": {serial: len(result) for serial, result in zip(DEVICES, results)},
              "tests": sorted(f"{cls}#{method}" for cls, method in expected)}
    (OUTPUT / "result.json").write_text(json.dumps(report, indent=2))
    print(json.dumps({key: value for key, value in report.items() if key != "tests"}), flush=True)
