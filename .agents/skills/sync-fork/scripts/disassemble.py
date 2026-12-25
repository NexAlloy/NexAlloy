#!/usr/bin/env python3
"""Disassemble only the dex files of an APK that mention what you are looking for, and print the matching smali files."""

import argparse
import subprocess
import sys
import tempfile
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
BAKSMALI = Path("~/.local/share/sexalloy/tools/baksmali.jar").expanduser()

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("apks", nargs="+", type=Path)
parser.add_argument("--class", dest="classes", action="append", default=[], metavar="DESCRIPTOR",
                    help="Class to disassemble, such as 'Lcom/x/Foo;' (repeatable)")
parser.add_argument("--contains", action="append", default=[], metavar="TEXT",
                    help="Disassemble the dex files with this string, type or member name (repeatable)")
parser.add_argument("--all", action="store_true", help="Disassemble everything: over 1 GB per large app")
parser.add_argument("--out", type=Path, default=ROOT / "captures/smali")
parser.add_argument("--jobs", type=int, default=2, help="baksmali processes to run at once")
args = parser.parse_args()
if not (args.classes or args.contains or args.all):
    parser.error("pass --class, --contains or --all")


def disassemble(apk, dex):
    """Returns the matching smali files and an error message, if any."""
    with zipfile.ZipFile(apk) as archive:
        data = archive.read(dex)
    texts = [text for text in args.contains if text.encode() in data]
    classes = [name for name in args.classes if name.encode() in data]
    if not (texts or classes or args.all):
        return [], None

    out = args.out / apk.stem / dex.removesuffix(".dex")
    done = out / ".complete"
    error = None
    if not done.exists():
        whole = args.all or texts
        out.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile(dir=out, suffix=".dex") as file:
            file.write(data)
            file.flush()
            command = ["java", "-Xmx2g", "-jar", str(BAKSMALI), "d", "-j", "4", file.name, "-o", str(out)]
            if not whole:
                command += ["--classes", ",".join(classes)]
            run = subprocess.run(command, capture_output=True, text=True)
        if run.returncode:
            lines = (run.stderr or run.stdout).strip().splitlines()
            error = f"{apk.name}/{dex}: baksmali exited with {run.returncode}: {lines[0] if lines else 'no output'}"
        elif whole:
            done.touch()

    files = {path for path in (out / f"{name[1:-1]}.smali" for name in classes) if path.exists()}
    if texts:
        found = subprocess.run(["grep", "-rlF", "--include=*.smali", *(arg for text in texts for arg in ("-e", text)), str(out)],
                               capture_output=True, text=True).stdout
        files.update(map(Path, found.splitlines()))
    return sorted(files), error


tasks = []
for apk in args.apks:
    with zipfile.ZipFile(apk) as archive:
        tasks += [(apk, name) for name in archive.namelist() if name.startswith("classes") and name.endswith(".dex")]

matched = failed = False
with ThreadPoolExecutor(args.jobs) as pool:
    for files, error in pool.map(lambda task: disassemble(*task), tasks):
        for path in files:
            matched = True
            print(path)
        if error:
            failed = True
            print(error, file=sys.stderr)
if args.all:
    print(f"Disassembled into {args.out}")
elif not matched:
    print("No match", file=sys.stderr)
sys.exit(1 if failed or not (matched or args.all) else 0)
