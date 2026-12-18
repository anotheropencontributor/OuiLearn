# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Run tests of the built iOS app on a simulator, and run the ones that fail once more.

    run_ios_tests.py iPhone|iPad [--look light|dark] [--text-size NAME] SELECTION...

SELECTION is xcodebuild's own (`-only-testing:Target/Class/test`, `-skip-testing:Target/Class`).
The app and its tests are already built (`xcodebuild build-for-testing`).

A runner's Mac has three processors and 7 GB, and at busy hours its simulator can take minutes to
start and XCTest runs out of time talking to it: launching the app, reading the screen, sending a
key. So the simulator is started here, alone, before xcodebuild is, the tests wait until the Mac
has a processor to spare, and a test that fails is run a second time on a simulator started anew.
A test that fails twice fails the step. One that passes the second time leaves a warning on the
run that names it, so a test that often needs its second run is seen.
"""
import json
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
LOG = Path("build.log")
CASE = re.compile(r"Test Case '-\[(\w+)\.(\w+) (\w+)\]' (started|passed|failed|skipped)")


def simctl(*args, timeout=120):
    return subprocess.run(["xcrun", "simctl", *args], capture_output=True, text=True, timeout=timeout)


def start(udid, look, text_size):
    """Leaves [udid] as the only simulator running, started and with the look asked for."""
    listed = json.loads(simctl("list", "devices", "-j").stdout or "{}").get("devices", {})
    for devices in listed.values():
        for device in devices:
            if device.get("state") == "Booted" and device.get("udid") != udid:
                print(f"Shutting down {device.get('name')}, so one simulator has the memory", flush=True)
                simctl("shutdown", device["udid"])
    # Returns once the simulator has finished starting, and at once if it is already running.
    subprocess.run(["xcrun", "simctl", "bootstatus", udid, "-b"], check=True, timeout=900)
    if look:
        simctl("ui", udid, "appearance", look)
    if text_size:
        simctl("ui", udid, "content_size", text_size)


def wait_until_quiet(limit=60):
    """Waits, [limit] seconds at most, until half of the Mac's processor time is idle."""
    end = time.time() + limit
    idle = None
    while time.time() < end:
        try:
            sample = subprocess.run(["top", "-l", "2", "-n", "0", "-s", "3"], capture_output=True, text=True, timeout=30).stdout
        except (OSError, subprocess.TimeoutExpired):
            return
        found = re.findall(r"CPU usage:.*?([\d.]+)% idle", sample)
        if not found:
            return
        # The first sample is the average since the Mac started; the last is the last three seconds.
        idle = float(found[-1])
        if idle >= 50:
            break
    print(f"The Mac is {idle:.0f}% idle; starting the tests" if idle is not None else "Starting the tests", flush=True)


def run(udid, selection):
    """Runs the tests and returns xcodebuild's exit code, the tests that didn't pass and the first errors."""
    command = [
        "xcodebuild", "test-without-building", "-project", "ios/OuiLearn.xcodeproj", "-scheme", "OuiLearn",
        "-destination", f"id={udid}", "-derivedDataPath", "build/ios-simulator",
        # After a failed test xcodebuild otherwise spends minutes collecting a system report nobody reads.
        "-parallel-testing-enabled", "NO", "-collect-test-diagnostics", "never",
        *selection, "CODE_SIGNING_ALLOWED=NO",
    ]
    state = {}
    errors = []
    with LOG.open("a", encoding="utf-8") as log:
        process = subprocess.Popen(
            command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace"
        )
        for line in process.stdout:
            sys.stdout.write(line)
            log.write(line)
            if line.startswith("LAYOUTIMG"):
                continue
            case = CASE.search(line)
            if case:
                state["/".join(case.group(1, 2, 3))] = case.group(4)
            elif len(errors) < 3 and (" error: " in line or "encountered an error" in line):
                errors.append(line.strip()[:400])
        code = process.wait()
    sys.stdout.flush()
    # A test that started and never ended took the test runner down with it.
    return code, [name for name, result in state.items() if result in ("failed", "started")], errors


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    args = sys.argv[1:]
    if not args or args[0] not in ("iPhone", "iPad"):
        sys.exit(__doc__)
    kind, look, text_size = args.pop(0), None, None
    while args and args[0] in ("--look", "--text-size"):
        if args.pop(0) == "--look":
            look = args.pop(0)
        else:
            text_size = args.pop(0)
    selection = args
    udid = subprocess.run(
        [sys.executable, str(HERE / "pick_simulator.py"), kind], check=True, capture_output=True, text=True
    ).stdout.strip()

    first = None
    for attempt in (1, 2):
        try:
            start(udid, look, text_size)
            wait_until_quiet()
            code, failed, errors = run(udid, selection)
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
            code, failed, errors = 1, [], [f"The simulator didn't start: {error}"]
            print(errors[0], flush=True)
        if code == 0:
            if first:
                what = ", ".join(first[0]) or "The test run"
                why = " | ".join(first[1]) or "no error line in the log"
                print(f"::warning title=iOS tests run twice::{what} failed on the first run and passed on the second. First run: {why}")
            return 0
        if attempt == 1:
            first = (failed, errors)
            # Only what failed runs again; when no test got as far as failing, the same tests do.
            if failed:
                selection = [f"-only-testing:{name}" for name in failed]
            print(f"IOSTESTS the run failed ({', '.join(failed) or 'before any test ended'}); running it once more on a simulator started anew", flush=True)
            simctl("shutdown", udid)
    return code


if __name__ == "__main__":
    sys.exit(main())
