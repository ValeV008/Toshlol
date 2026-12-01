"""Verify the complete Android 10 suite across both AVDs using two runner shards."""

from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import hashlib
import json
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

DEVICES = ("emulator-5554", "emulator-5556")
RUNNER = "com.toshlol.finance.test/androidx.test.runner.AndroidJUnitRunner"
APKS = (
    Path("app/build/outputs/apk/debug/app-debug.apk"),
    Path("app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"),
)
DEVICE_OUTPUT = "/sdcard/Android/data/com.toshlol.finance/files/test-output"


def adb(serial, arguments, log, timeout=180):
    command = ["adb", "-s", serial, *arguments]
    with log.open("w", encoding="utf-8") as stream:
        stream.write(subprocess.list2cmdline(command) + "\n")
        stream.flush()
        subprocess.run(command, stdout=stream, stderr=subprocess.STDOUT, check=True, timeout=timeout)
    return log.read_text(encoding="utf-8")


def parse_results(output):
    fields = {}
    records = []
    for line in output.splitlines():
        if line.startswith("INSTRUMENTATION_STATUS: "):
            key, _, value = line.removeprefix("INSTRUMENTATION_STATUS: ").partition("=")
            fields[key] = value
        elif line.startswith("INSTRUMENTATION_STATUS_CODE: "):
            code = int(line.split(": ")[1])
            if code != 1 and "class" in fields and "test" in fields:
                records.append((fields["class"], fields["test"], code))
            fields = {}
    return records


def install(serial, output):
    api_level = adb(serial, ["shell", "getprop", "ro.build.version.sdk"], output / f"{serial}-api.txt").split("\n", 1)[1].strip()
    assert api_level == "29", f"{serial} runs Android API {api_level}"
    adb(serial, ["shell", "getprop", "ro.product.cpu.abi"], output / f"{serial}-abi.txt")
    adb(serial, ["shell", "wm", "size"], output / f"{serial}-size.txt")
    adb(serial, ["shell", "wm", "density"], output / f"{serial}-density.txt")
    for index, apk in enumerate(APKS):
        assert "Success" in adb(serial, ["install", "-r", str(apk)], output / f"{serial}-install-{index}.txt")
    adb(serial, ["shell", "input", "keyevent", "KEYCODE_WAKEUP"], output / f"{serial}-wake.txt")
    adb(serial, ["shell", "wm", "dismiss-keyguard"], output / f"{serial}-unlock.txt")


def run_shard(serial, index, output):
    device_path = f"{DEVICE_OUTPUT}/ticket09-{output.name}"
    result = adb(
        serial,
        ["shell", "am", "instrument", "-w", "-r", "-e", "numShards", str(len(DEVICES)),
         "-e", "shardIndex", str(index), "-e", "additionalTestOutputDir", device_path, RUNNER],
        output / f"{serial}-suite.txt",
        timeout=3600,
    )
    records = parse_results(result)
    passed = records and all(code == 0 for _, _, code in records) and re.search(
        rf"^OK \({len(records)} tests?\)$", result, re.MULTILINE,
    )
    suite = ET.Element("testsuite", name=serial, tests=str(len(records)),
                       failures=str(sum(code in (-1, -2) for _, _, code in records)),
                       errors="0", skipped=str(sum(code in (-3, -4) for _, _, code in records)))
    for class_name, method, code in records:
        case = ET.SubElement(suite, "testcase", classname=class_name, name=method)
        if code in (-3, -4):
            ET.SubElement(case, "skipped", message=f"Instrumentation status {code}")
        elif code != 0:
            ET.SubElement(case, "failure", message=f"Instrumentation status {code}")
    ET.ElementTree(suite).write(output / f"TEST-{serial}.xml", encoding="utf-8", xml_declaration=True)
    if not passed:
        with (output / f"{serial}-failure-capture.txt").open("w", encoding="utf-8") as stream:
            subprocess.run(
                ["adb", "-s", serial, "pull", f"{device_path}/ui-failures", str(output / f"{serial}-failures")],
                stdout=stream, stderr=subprocess.STDOUT, timeout=180, check=False,
            )
        adb(serial, ["logcat", "-d", "-t", "2000", "-v", "threadtime"], output / f"{serial}-logcat.txt")
    print(f"{serial}: {len(records)} results", flush=True)
    assert passed, f"Failed shard {serial}"
    test_ids = {(class_name, method) for class_name, method, _ in records}
    assert len(test_ids) == len(records), f"Duplicate tests within {serial}"
    return test_ids


def main(output):
    output.mkdir(parents=True)
    (output / "apk-hashes.json").write_text(json.dumps({str(p): hashlib.sha256(p.read_bytes()).hexdigest() for p in APKS}, indent=2))
    with ThreadPoolExecutor(max_workers=len(DEVICES)) as pool:
        list(pool.map(lambda serial: install(serial, output), DEVICES))
        discovery = adb(DEVICES[0], ["shell", "am", "instrument", "-w", "-r", "-e", "log", "true", RUNNER],
                        output / "discovery.txt")
        expected = {(class_name, method) for class_name, method, _ in parse_results(discovery)}
        assert expected and re.search(rf"^OK \({len(expected)} tests?\)$", discovery, re.MULTILINE)
        shards = list(pool.map(lambda pair: run_shard(pair[1], pair[0], output), enumerate(DEVICES)))
    assert len(set.union(*shards)) == sum(map(len, shards)), "Duplicate tests between shards"
    assert set.union(*shards) == expected, "Missing or unexpected tests"
    summary = {"discovered": len(expected), "passed": len(expected), "failures": 0, "errors": 0, "skipped": 0,
               "shards": dict(zip(DEVICES, map(len, shards)))}
    (output / "result.json").write_text(json.dumps(
        {**summary, "tests": sorted(f"{class_name}#{method}" for class_name, method in expected)}, indent=2))
    print(json.dumps(summary, indent=2), flush=True)


if __name__ == "__main__":
    main(Path(sys.argv[1]))
