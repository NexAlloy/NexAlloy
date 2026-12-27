"""Measure YouTube UI jank in a running Android environment using adb."""

import argparse
import json
import re
import shlex
import statistics
import subprocess
import time
from collections import Counter
from pathlib import Path
from urllib.parse import quote


APP = "com.google.android.youtube"
MODULE = "io.github.chsbuffer.revancedxposed"
BOUNDS = r" (-?\d+),(-?\d+)-(-?\d+),(-?\d+)"


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def frames(dump):
    # Process summary precedes per-window summaries. Count it exactly once.
    def count(label):
        match = re.search(rf"^{label}: (\d+)", dump, re.M)
        require(match, f"Missing gfxinfo counter {label}")
        return int(match[1])

    total, janky = count("Total frames rendered"), count("Janky frames")
    require(0 <= janky <= total and total > 0, "Empty or invalid frame sample")
    main, inputs, layout, hz = [], [], [], []
    seen, fields = set(), []
    for line in dump.splitlines():
        if line.startswith("Flags,"):
            fields = line.rstrip(",").split(",")
        # Some builds mark every regular UI frame with bit 0x20.
        if not fields or not line.startswith(("0,", "32,")):
            continue
        row = dict(zip(fields, map(int, line.rstrip(",").split(","))))
        vsync = row["IntendedVsync"]
        start, end = row["HandleInputStart"], row["SyncQueued"]
        if vsync in seen or not end > start >= vsync > 0:
            continue
        seen.add(vsync)
        # Some builds swap the interval and start timestamp columns. Skip missing
        # intervals instead of inferring a rate from gaps between rendered frames.
        for key in ("FrameInterval", "FrameStartTime"):
            period = row.get(key, 0)
            if 2_000_000 <= period <= 100_000_000:
                hz.append(round(1e9 / period))
                break
        main.append(end - start)
        if row.get("InputEventId") and start <= row["AnimationStart"] <= end:
            inputs.append(row["AnimationStart"] - start)
        if start <= row["PerformTraversalsStart"] <= row["DrawStart"] <= end:
            layout.append(row["DrawStart"] - row["PerformTraversalsStart"])
    require(main, "No usable framestats rows")
    return dict(total=total, janky=janky, main=main, inputs=inputs, layout=layout, hz=hz)


def summarize(runs):
    def ms(values):
        if not values:
            return "n/a"
        values.sort()
        p95 = values[(95 * len(values) - 1) // 100]
        return f"{statistics.median(values)/1e6:.2f}/{p95/1e6:.2f}"

    for leg in ("scroll", "fling", "collapse", "expand"):
        samples = [s for run in runs for s in run["samples"] if s["leg"] == leg]
        if samples:
            jank = sum(s["janky"] for s in samples)
            total = sum(s["total"] for s in samples)
            rates = Counter(rate for s in samples for rate in s.get("hz", []))
            intervals = ", ".join(f"{rate} Hz × {rates[rate]}" for rate in sorted(rates))
            print(f"{leg:9} n={len(samples)} {jank}/{total} ({100*jank/total:.2f}%)",
                  *(f"{k}={ms([x for s in samples for x in s[k]])}" for k in ("main", "inputs", "layout")),
                  f"intervals=[{intervals or 'n/a'}]")


class Device:
    def __init__(self, args):
        self.args = args
        self.samples = []
        self.launches = []
        self.width, self.height = map(int, re.findall(r"(\d+)x(\d+)", self.shell("wm size"))[-1])
        require(self.height > self.width, "Set portrait orientation first")

    def adb(self, *command):
        return subprocess.check_output(["adb", "-s", self.args.serial, *command],
                                       text=True, errors="replace", timeout=30).rstrip()

    def shell(self, command):
        return self.adb("shell", command)

    def check_process(self):
        require(self.shell(f"pidof {APP}") == self.pid, "YouTube process changed")
        require(APP in self.shell("dumpsys window | grep mCurrentFocus"), "YouTube lost focus")

    def check_logs(self):
        logs = self.adb("logcat", "-d", f"--pid={self.pid}")
        require(not re.search(r"Error while applying patches|Exception in hook|FATAL EXCEPTION", logs),
                "Startup or hook errors in logcat")
        return logs

    def launch(self, url, ready):
        if self.args.reuse:
            original = self.shell(f"pidof {APP}")
        else:
            self.shell(f"am force-stop {APP}")
        self.shell(f"am start -a android.intent.action.VIEW -d {shlex.quote(url)} -p {APP}")
        time.sleep(6)
        for _ in range(35):
            if ready():
                break
            time.sleep(1)
        else:
            raise RuntimeError("Screen did not become ready. Inspect the foreground UI and playback.")
        time.sleep(3)
        self.pid = self.shell(f"pidof {APP}")
        if self.args.reuse:
            require(original == self.pid, "Expected the original YouTube process")
        self.check_process()
        logs = self.check_logs()
        version = re.search(r"NexAlloy version: (.+)", logs)
        # Some frameworks send XposedBridge.log only to the manager. Require
        # both the module's DexKit library and its current patch cache ID.
        library = any(MODULE in line and "/libdexkit.so" in line for line in logs.splitlines())
        cache = re.search(r"morphe: .*cache ID\s*:\s*\d+-([a-f0-9]+)\b", logs)
        module = version[1] if version else None
        if not module and library and cache:
            module = f"patch cache {cache[1]}"
        require(logs and (module is not None if self.args.expect == "on" else not (module or library or cache)),
                f"Cannot confirm requested module state for PID {self.pid}")
        self.launches.append(dict(pid=self.pid, module=module))
        print(self.launches[-1], flush=True)

    def measure(self, leg, gesture, warm):
        gfx = f"dumpsys gfxinfo {APP}"
        if warm:
            self.shell(gesture)
            return
        dump = self.shell(f"{gfx} reset >/dev/null && {gesture} && {gfx} framestats")
        self.samples.append(dict(leg=leg, **frames(dump)))

    def first_item(self):
        # A reused activity can keep the previous results VISIBLE inside a GONE pane.
        # On multi-window devices, "top" can block on an unrelated activity.
        rows = self.shell(f"dumpsys activity {APP}" + r" | grep -E '\{[0-9a-f]+ [VIG]' || true")
        hidden = results = None
        for row in rows.splitlines():
            depth = len(row) - len(row.lstrip())
            if hidden is not None and depth > hidden:
                continue
            hidden = None
            if results is not None and depth <= results:
                results = None
            if re.search(r"\{[0-9a-f]+ [IG]", row):
                hidden = depth
            elif "RecyclerView{" in row and re.search(r"app:id/results[ }]", row):
                results = depth
            elif results is not None and depth == results + 2:
                match = re.search(r"\{(\w+) V.*?" + BOUNDS, row)
                if match and int(match[5]) > 0:
                    return match[1], match[3]
        return None

    def lists(self):
        self.launch("https://www.youtube.com/results?search_query=" + quote(self.args.query, safe=""),
                    self.first_item)
        x = round(self.width * .476)
        for leg, low, high, speed, rest in (("scroll", .708, .318, 600, .5),
                                            ("fling", .758, .265, 240, 1)):
            bottom, top = round(self.height * low), round(self.height * high)
            for i in range(self.args.pairs + 1):
                for start, end in ((bottom, top), (top, bottom)):
                    before = self.first_item()
                    self.measure(leg, f"input swipe {x} {start} {x} {end} {speed} && sleep {rest}", i == 0)
                    after = self.first_item()
                    require(before and after and after != before, f"List did not move during {leg} pair {i}")
            self.check_process()
        self.check_logs()

    def playing(self):
        session = self.shell(f"dumpsys media_session | grep -F -A 21 'package={APP}' || true")
        # Android reports the same playing state as either 3 or PLAYING(3).
        return any(re.search(r"state=(?:3|PLAYING\(3\)),", entry)
                   and "description=" in entry and self.args.title in entry
                   for entry in session.split(f"package={APP}")[1:])

    def player(self, mini):
        views = self.shell(f"dumpsys activity {APP}" + " | grep 'app:id/watch_player[ }]' | grep ' VF'")
        boxes = re.findall(BOUNDS + r" #", views)
        require(boxes and self.playing(), "Missing player, wrong title or playback stalled")
        left, top, right, bottom = map(int, boxes[-1])
        x, y = (left + right) // 2, (top + bottom) // 2
        width = right - left
        require(0 < x < self.width and 0 < y < self.height and bottom > top, "Invalid player bounds")
        if mini:
            require(0 < width < self.width * .85 and y > self.height * .45, "Expected miniplayer")
        else:
            require(width == self.width, "Expected full-width portrait player")
        return x, y

    def video(self):
        self.launch("https://www.youtube.com/watch?v=" + quote(self.args.video, safe=""), self.playing)
        x, y = self.player(False)
        for i in range(self.args.trips + 1):
            self.measure("collapse", f"input swipe {x} {y} {x} {round(self.height*.725)} 410 && sleep .73", i == 0)
            mx, my = self.player(True)
            self.measure("expand", f"input tap {mx} {my} && sleep .86", i == 0)
            x, y = self.player(False)
        self.check_process()
        self.check_logs()

    def run(self):
        info = dict(serial=self.args.serial, expect=self.args.expect, size=[self.width, self.height],
                    density=int(self.shell("wm density").split()[-1]),
                    youtube=self.shell(f"dumpsys package {APP} | grep versionName").strip(),
                    module_apk=self.shell(f'sha256sum "$(pm path {MODULE} | head -1 | cut -d: -f2)"').split()[0],
                    query=self.args.query, video=self.args.video)
        if self.args.reuse:
            info["reuse"] = True
        print(info, flush=True)
        if self.args.scenario in ("list", "both"):
            self.lists()
        if self.args.scenario in ("player", "both"):
            self.video()
        return dict(info=info, launches=self.launches, samples=self.samples)


def main():
    parser = argparse.ArgumentParser(description="YouTube UI frame counters and median/p95 phase times in ms")
    commands = parser.add_subparsers(dest="action", required=True)
    run = commands.add_parser("run", help="Force-stop and relaunch YouTube. Keep the device unlocked.")
    run.add_argument("--serial", required=True)
    run.add_argument("--expect", choices=["on", "off"], required=True)
    run.add_argument("--scenario", choices=["list", "player", "both"], default="both")
    run.add_argument("--reuse", action="store_true", help="Keep a preconditioned YouTube process and check its PID")
    run.add_argument("--output", type=Path, required=True)
    run.add_argument("--pairs", type=int, default=6)
    run.add_argument("--trips", type=int, default=10)
    run.add_argument("--query", default="android")
    run.add_argument("--video", default="ZK3O402wf1c")
    run.add_argument("--title", default="MIT", help="Expected media description substring")
    commands.add_parser("summary").add_argument("files", nargs="+", type=Path)
    args = parser.parse_args()
    if args.action == "summary":
        runs = [json.loads(path.read_text()) for path in args.files]
        require(all(r["info"] == runs[0]["info"] for r in runs), "Mix of devices, builds or conditions")
        summarize(runs)
        return
    require(args.pairs > 0 and args.trips > 0 and args.title, "Supply positive counts and a title")
    require(not args.output.exists(), "Choose a fresh output path")
    result = Device(args).run()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x") as file:
        json.dump(result, file)
    summarize([result])


if __name__ == "__main__":
    main()
