#!/usr/bin/env python3
"""Download the latest APK of every tested app into a shared store and link the newest ones into app/binaries."""

import argparse
import glob
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
TEST_APPS = ROOT / "app/src/test/java/io/github/nexalloy/FingerprintTestReport.kt"
SPLIT_PACKAGES = {"com.zhiliaoapp.musically": "df_a_dex", "com.ss.android.ugc.trill": "df_a_dex"}
URL = "https://play.chsbuffer.work/download/{package}/{code}/{split}.apk?device_name=px_9a"
DEX = re.compile(r"classes(\d*)\.dex")
# curl: could not resolve, could not connect, timed out.
HOST_DOWN_EXITS = {6, 7, 28}
# Cloudflare: the origin server behind it is down or unreachable.
HOST_DOWN_STATUSES = {"520", "521", "522", "523", "524", "530"}


class HostDown(Exception):
    """The download host itself is unreachable, so every other app would fail the same way."""


def packages():
    return re.findall(r'TestApp\("([^"]+)"', TEST_APPS.read_text())


def aapt2():
    sdk = os.environ.get("ANDROID_HOME") or os.path.expanduser("~/Android/Sdk")
    tools = sorted(glob.glob(f"{sdk}/build-tools/*/aapt2"))
    if not tools:
        sys.exit(f"aapt2 not found under {sdk}/build-tools")
    return tools[-1]


def manifest(apk):
    badging = subprocess.run([aapt2(), "dump", "badging", str(apk)], capture_output=True, text=True).stdout
    info = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", badging)
    if not info:
        raise ValueError(f"{apk} has no readable manifest")
    return info.group(1), int(info.group(2)), info.group(3)


def download(package, code, split, out):
    url = URL.format(package=package, code=code, split=split)
    curl = subprocess.run(
        ["curl", "--fail", "--location", "--silent", "--show-error", "--connect-timeout", "20", "--max-time", "1800",
         "--write-out", "%{http_code}", "--output", str(out), url],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    if curl.returncode == 0:
        return
    error = curl.stderr.strip() or f"curl exited with {curl.returncode}"
    if curl.returncode in HOST_DOWN_EXITS or curl.stdout in HOST_DOWN_STATUSES:
        raise HostDown(error)
    raise RuntimeError(error)


def dex_number(name):
    return int(DEX.fullmatch(name).group(1) or 1)


def append_split_dex(apk, split):
    with zipfile.ZipFile(apk, "a", zipfile.ZIP_STORED) as base, zipfile.ZipFile(split) as source:
        count = max(dex_number(name) for name in base.namelist() if DEX.fullmatch(name))
        for name in sorted((name for name in source.namelist() if DEX.fullmatch(name)), key=dex_number):
            count += 1
            base.writestr(f"classes{count}.dex", source.read(name))


def stored(store, package):
    apks = []
    for path in (store / package).glob("*.apk"):
        match = re.search(r"-(\d+)\.apk$", path.name)
        if match:
            apks.append((int(match.group(1)), path))
    return [path for _, path in sorted(apks, reverse=True)]


def fetch(store, package):
    (store / package).mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=store) as tmp:
        base = Path(tmp) / "base.apk"
        download(package, 0, "base", base)
        name, code, version = manifest(base)
        if name != package:
            raise ValueError(f"expected {package}, got {name}")

        target = store / package / f"{package}-{version}-{code}.apk"
        if target.exists():
            return None

        split = SPLIT_PACKAGES.get(package)
        if split:
            split_apk = Path(tmp) / f"{split}.apk"
            download(package, code, split, split_apk)
            append_split_dex(base, split_apk)
        base.rename(target)
        return target


def link(store, binaries, package, keep):
    folder = binaries / package
    folder.mkdir(parents=True, exist_ok=True)
    for path in folder.iterdir():
        if path.is_symlink():
            path.unlink()
    for apk in stored(store, package)[:keep]:
        (folder / apk.name).symlink_to(apk)


parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("packages", nargs="*", help="Defaults to every app in FingerprintTestReport.testApps")
parser.add_argument("--store", type=Path, default=Path(os.environ.get("APK_STORE", "~/.local/share/sexalloy/apks")).expanduser())
parser.add_argument("--binaries", type=Path, default=ROOT / "app/binaries")
parser.add_argument("--keep", type=int, default=2, help="Newest versions per app to link into app/binaries")
parser.add_argument("--no-download", action="store_true", help="Only relink what the store already has")
args = parser.parse_args()

failed = []
host_down = False
for package in args.packages or packages():
    if host_down:
        failed.append(package)
        print(f"{package}: skipped, download host is down", file=sys.stderr, flush=True)
    elif not args.no_download:
        try:
            new = fetch(args.store, package)
            print(f"{package}: {'new ' + new.name if new else 'up to date'}", flush=True)
        except Exception as e:
            host_down = isinstance(e, HostDown)
            failed.append(package)
            print(f"{package}: download failed: {e}", file=sys.stderr, flush=True)
    link(args.store, args.binaries, package, args.keep)

sys.exit(1 if failed else 0)
