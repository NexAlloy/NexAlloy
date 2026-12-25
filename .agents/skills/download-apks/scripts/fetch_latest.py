#!/usr/bin/env python3
"""Download the latest APK of every tested app into a shared store and link the newest ones into app/binaries."""

import argparse
import base64
import glob
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.parse import parse_qs, unquote, urlsplit

ROOT = Path(__file__).resolve().parents[4]
TEST_APPS = ROOT / "app/src/test/java/io/github/nexalloy/FingerprintTestReport.kt"
SPLIT_PACKAGES = {"com.zhiliaoapp.musically": "df_a_dex", "com.ss.android.ugc.trill": "df_a_dex"}
URL = "https://play.chsbuffer.work/download/{package}/{code}/{split}.apk?device_name=px_9a"
# Redirects to a file whose URL names the version, so checking for updates downloads nothing.
APKPURE_URL = "https://d.apkpure.com/b/APK/{package}?version=latest"
APKPURE_AGENT = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36"
# APKPure lists these next to the phone builds.
OTHER_BUILDS = re.compile(r"\b(alpha|beta|tv|wear|secondary)\b", re.IGNORECASE)
DEX = re.compile(r"classes(\d*)\.dex")
# curl: could not resolve, could not connect, timed out.
HOST_DOWN_EXITS = {6, 7, 28}
# Cloudflare: the origin server behind it is down or unreachable.
HOST_DOWN_STATUSES = {"520", "521", "522", "523", "524", "530"}


class HostDown(Exception):
    """The download host itself is unreachable, so every other app would fail the same way."""


def packages():
    return re.findall(r'TestApp\("([^"]+)"', TEST_APPS.read_text())


def build_tool(name):
    sdk = os.environ.get("ANDROID_HOME") or os.path.expanduser("~/Android/Sdk")
    tools = sorted(glob.glob(f"{sdk}/build-tools/*/{name}"))
    if not tools:
        sys.exit(f"{name} not found under {sdk}/build-tools")
    return tools[-1]


def manifest(apk):
    badging = subprocess.run([build_tool("aapt2"), "dump", "badging", str(apk)], capture_output=True, text=True).stdout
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


def version_number(version):
    return [int(part) for part in re.match(r"[\d.]*", version).group().split(".") if part]


def apkpure_latest(package):
    """The (version name, version code) APKPure offers."""
    curl = subprocess.run(
        ["curl", "--silent", "--show-error", "--max-time", "30", "--user-agent", APKPURE_AGENT, "--output", os.devnull,
         "--write-out", "%{http_code} %{redirect_url}", APKPURE_URL.format(package=package)],
        capture_output=True, text=True)
    status, _, location = curl.stdout.partition(" ")
    if not location:
        raise ValueError(f"APKPure has no download (HTTP {status})")
    url = urlsplit(location)
    file_id = url.path.rsplit("/", 1)[-1]
    file_id = base64.urlsafe_b64decode(file_id + "=" * (-len(file_id) % 4)).decode()
    code = re.fullmatch(re.escape(package) + r"_(\d+)_\w+", file_id)
    name = re.search(r"_([^_]+)_APKPure\.x?apk$", unquote(parse_qs(url.query).get("filename", [""])[0]))
    if not code or not name:
        raise ValueError("APKPure's redirect does not name a version")
    return name.group(1), int(code.group(1))


def signers(apk, trusted=False):
    """SHA-256 digests of the certificates that signed the APK. Raises if the signature is invalid, unless trusted."""
    run = subprocess.run([build_tool("apksigner"), "verify", "--print-certs", str(apk)], capture_output=True, text=True)
    if run.returncode == 0:
        return set(re.findall(r"^(?!Source Stamp).*certificate SHA-256 digest: (\w+)", run.stdout, re.MULTILINE))
    if not trusted:
        raise ValueError("the APK's signature is invalid")
    # Merging a split into a stored APK breaks its signature but keeps the certificate.
    run = subprocess.run(["keytool", "-printcert", "-jarfile", str(apk)], capture_output=True, text=True)
    return {digest.replace(":", "").lower() for digest in re.findall(r"SHA256: ([\w:]+)", run.stdout)}


def fetch_from_apkpure(store, package, latest):
    """Downloads APKPure's build if it is newer than the stored one and has the same signer."""
    version, code = latest
    current = next(iter(stored(store, package)), None)
    if not current:
        raise ValueError("no stored APK to compare the APKPure signature with")
    current_version = current.name[len(package) + 1:].rsplit("-", 1)[0]
    if version == current_version:
        return None
    if OTHER_BUILDS.search(version) or version_number(version) <= version_number(current_version):
        raise ValueError(f"unknown, APKPure only has {version} and the store has {current_version}")

    with tempfile.TemporaryDirectory(dir=store) as tmp:
        file = Path(tmp) / "download"
        subprocess.run(["curl", "--fail", "--location", "--silent", "--show-error", "--connect-timeout", "20", "--max-time", "1800",
                        "--user-agent", APKPURE_AGENT, "--output", str(file), APKPURE_URL.format(package=package)], check=True)
        split = SPLIT_PACKAGES.get(package)
        with zipfile.ZipFile(file) as archive:
            names = archive.namelist()
            base = Path(archive.extract(f"{package}.apk", tmp)) if f"{package}.apk" in names else file
            split_apk = Path(archive.extract(f"{split}.apk", tmp)) if f"{split}.apk" in names else None
        if manifest(base) != (package, code, version):
            raise ValueError(f"expected {version} ({code}), got {manifest(base)}")
        expected = signers(current, trusted=True)
        if not expected or not expected <= signers(base):
            raise ValueError(f"APKPure's {version} is not signed by the same developer as {current.name}")
        if split_apk:
            signers(split_apk)
            append_split_dex(base, split_apk)
        target = store / package / f"{package}-{version}-{code}.apk"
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


def update(package, get):
    try:
        new = get()
        print(f"{package}: {'new ' + new.name if new else 'up to date'}", flush=True)
    except HostDown:
        raise
    except Exception as e:
        failed.append(package)
        print(f"{package}: download failed: {e}", file=sys.stderr, flush=True)


selected = args.packages or packages()
if not args.no_download:
    for index, package in enumerate(selected):
        try:
            update(package, lambda: fetch(args.store, package))
        except HostDown as e:
            print(f"Download host is down ({e}), checking APKPure instead", file=sys.stderr, flush=True)
            remaining = selected[index:]
            with ThreadPoolExecutor(6) as pool:
                checks = [pool.submit(apkpure_latest, package) for package in remaining]
            for package, check in zip(remaining, checks):
                update(package, lambda: fetch_from_apkpure(args.store, package, check.result()))
            break
for package in selected:
    link(args.store, args.binaries, package, args.keep)

sys.exit(1 if failed else 0)
