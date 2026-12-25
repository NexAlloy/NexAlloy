---
name: download-apks
description: Download original APKs for NexAlloy testing. Prefer the private gplay CLI when provided by the environment, then fall back to play.chsbuffer.work. Track verified version codes and the latest builds.
---

# Download APKs

## Choose the download source

Reuse an existing verified APK for the requested package and code. For downloads and Google Play lookups, use the following order. To [find the latest version](#find-the-latest-version), also check APKMirror and information from the user.

1. Check `command -v gplay` in the current environment. `gplay` is private. Use it first only when the environment already provides it. Do not install it or substitute a similarly named public tool.
2. If `gplay` is absent or cannot supply the requested APK, use `play.chsbuffer.work` through the fallback script below.

Assume `jq` is available.

### Store selection

Both sources share the same backend. **Omit `--old-store` and `old_store=1` by default**, including for fingerprint inputs and latest-version checks. Use the default Aurora mode in `gplay`.

- For a standalone APK, pinned or latest, opt into the legacy store only for apps verified to deliver one. The current exceptions are **YouTube** (`com.google.android.youtube`) and **YouTube Music** (`com.google.android.apps.youtube.music`).
- Omit `--version-code` when the latest build offered to that Play profile is sufficient. Pin the verified code for a specific build. With no code, both profiles offered YouTube `21.50.522` even though `21.51.366-BETA` was downloadable by code.
- With Aurora on `px_9a`, YouTube `1561325177` and Music `95051240` returned splits normally and a single APK with `--old-store`. The Music APK contained only `arm64-v8a` native libraries. Keep its ABI-specific cache entry.
- Use the normal store for Reddit, X and other apps. Legacy requests returned `AppNotSupported` for Reddit `2610110`, `2649050`, `2650080` and X `312520001`. Verify an actual standalone download before extending the exception list here and in the fallback script.

With `old_store=1` the endpoint only serves upstream's Google apps. Drop that parameter for this fork's other apps.

## Latest versions of every app

`fetch_latest.py` downloads the newest APK of every app in `FingerprintTestReport.testApps` into a shared store (`~/.local/share/sexalloy/apks`, override with `APK_STORE` or `--store`). It merges TikTok's `df_a_dex` split and symlinks the two newest versions of each app into `app/binaries/`, so every worktree tests the same files without downloading them again.

```sh
python3 .agents/skills/download-apks/scripts/fetch_latest.py
python3 .agents/skills/download-apks/scripts/fetch_latest.py com.instagram.android
python3 .agents/skills/download-apks/scripts/fetch_latest.py --no-download
```

When `play.chsbuffer.work` is down, the script falls back to APKPure. It reads the version from APKPure's redirect without downloading, and downloads a newer build only if `apksigner` verifies it and its certificate matches the newest stored APK. "Up to date" then means APKPure has nothing newer, which can lag behind Play.

## Choose versions and resolve codes

- For a Morphe version matrix, read the selected upstream checkout's `patches/src/main/kotlin/app/morphe/patches/<app>/shared/Constants.kt`. Download all supported and experimental targets for each affected app, including Reddit, plus the latest APK. Check the [required fingerprint coverage](../merge-upstream-patches/SKILL.md#4-verify) separately.
- For X (`com.twitter.android`), read the checked-out Piko [NewX targets](../../../piko/patches/src/main/kotlin/app/crimera/patches/newx/utils/Constants.kt).
- For YouTube, YouTube Music and X, [find the latest version](#find-the-latest-version) of each app independently on every refresh. Download and fingerprint-test all supported versions, all experimental versions, and the current latest version **even if it is a Beta or absent from the upstream lists**. Keep the exact manifest suffix (such as `-BETA` or `-prod.01`). A version in multiple groups needs only one test run.
- Once a newer APK is verified, follow [Retiring upstream versions](../test-fingerprints/SKILL.md#retiring-upstream-versions) to remove the previous latest version's cached codes and downloaded APKs if it is absent from both upstream lists. This also applies between upstream releases.
- For YouTube Music fingerprint testing, one `arm64-v8a` APK per version name is sufficient.
- For a historical version name, check the cache first. On a miss, open APKMirror's release/variant pages or indexed results and read the version name, code and architecture. APKMirror is the default source for these lookups.
- Cache verified codes for the allowed variants below immediately. Keep multiple codes for the same version name. Never derive a code from neighboring versions. Reuse cache hits without revisiting APKMirror.
- If APKMirror or the download endpoint presents a Cloudflare challenge or block, stop the batch and report the unresolved versions. Do not retry or bypass the block.
- Process version names in numeric ascending order, then codes in numeric ascending order. Select by the recorded architecture. Do not infer architecture from code suffixes. Confirm Android requirements separately when needed.

### Find the latest version

Read the [previous `; latest` marker](#track-the-latest-version) first. Compare candidates from all three sources. Any source can have the newest build.

1. **APKMirror.** Take the first entry in the app's newest-first release list, regardless of its Beta label. Open that release's relevant variant page or indexed result to obtain the version name, version code and ABI.
2. **The user.** Include any version name, version code, release link or original APK the user provides, even if APKMirror and Play do not list it. A user-provided code can be downloaded directly. If only the name is known, look up the code without guessing.
3. **Google Play.** Check the version offered to the current device profile with `gplay app "$package" --device px_9a | jq '{versionName, versionCode}'` when available. Otherwise use the fallback downloader with code `0` and read the manifest. During a staged rollout, Play may offer a newer code than APKMirror lists or an older build than one already known.

Compare version names numerically. For the same version name, check for a newer code within the same ABI or shared-code group. Download the newest candidate by its exact code and [verify the manifest](#verify-either-source) before moving the marker. If a newer candidate cannot be verified, report it and keep the previous marker and APK. Never downgrade the marker based on an older Play response.

### Allowed cache files

Read and edit the Git-tracked text files in `version-codes/<package>/` by hand. Keep changes with the task. Do not generate the cache from downloaded APKs or rewrite entire files. Preserve existing comments and unrelated mappings.

The only allowed filenames are **`x86_64.txt`, `arm64-v8a.txt`, and `universal.txt`**. Write one `versionName=versionCode` pair per line in numeric order. Blank lines, standalone comments starting with `;`, and inline comments after `;` are allowed.

- **YouTube (`com.google.android.youtube`), X (`com.twitter.android`) and Reddit (`com.reddit.frontpage`) use only `universal.txt`.** Their version codes are shared across ABIs, even for split deliveries. Reddit can publish multiple updates under one version name. Keep each distinct code for that name in the same file.
- For packages with ABI-specific codes, including YouTube Music (`com.google.android.apps.youtube.music`), use `universal.txt` for APKs containing all four ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`). Otherwise record the pair in each applicable 64-bit ABI file. Skip 32-bit-only variants. Never create combined ABI filenames or `unknown.txt`.
- If an ABI-specific base APK lacks native libraries, verify the ABI from the matching split or Play delivery metadata for that exact package and code. Leave it uncached if the ABI cannot be verified.
- When looking up a specific ABI, check both its file and `universal.txt` if present.

### Track the latest version

Reserve the inline comment `; latest` for the last verified latest build of a package. Separate additional notes with `;`. Only the exact lowercase word `latest` in an inline comment field is a marker.

```text
; YouTube
21.51.366-BETA=1561325177 ; latest
```

1. Before refreshing, look for `; latest` across all text files for the package. Note the previous version name, code and filename, then [check the current sources](#find-the-latest-version).
2. Once a newer build is verified, add or locate its exact mapping. Move only the `; latest` comment to that line, keeping one marker per package across all ABI files. Leave the marker in place when adding historical codes.
3. Check the previous version against [the retirement rules](../test-fingerprints/SKILL.md#retiring-upstream-versions). Moving the marker keeps the old mapping and APK until this separate check.

## Download and verify

Save downloaded APKs under `app/binaries/` using the placement and naming rules in [test-fingerprints](../test-fingerprints/SKILL.md). Set `output_apk` to the chosen path and create its parent directory.

### Preferred source when gplay is available

Use `latest` for the build offered to the current Play profile or a verified positive version code for a specific build. Pinned lookups can return `versionName: "Unknown"`. Read the version name from the downloaded manifest. Keep temporary links out of the version cache and reports.

For a normal fingerprint input, select the base APK.

```bash
set -euo pipefail
base=$(gplay download com.reddit.frontpage --version-code latest --device px_9a |
  jq -ce '.files[] | select(.name == "base.apk")')
```

For a standalone YouTube or Music APK, select the base only if the delivery contains no other files. The example pins a Beta. For the build offered by Play, omit `--version-code 1561325177`.

```bash
set -euo pipefail
base=$(gplay download com.google.android.youtube --version-code 1561325177 --device px_9a --old-store |
  jq -ce 'select([.files[].name] == ["base.apk"]) | .files[0]')
```

After either selection succeeds, immediately download and verify the same response.

```bash
jq -r '"url = " + (.url | @json)' <<< "$base" | curl -fsSL -K - -o "$output_apk"
sha256=$(jq -r '.sha256 // empty' <<< "$base")
if [ -n "$sha256" ]; then
  printf '%s  %s\n' "$sha256" "$output_apk" | sha256sum -c -
fi
```

### Fallback via play.chsbuffer.work

The fallback script downloads only `base.apk`. Use `latest` or `0` for the build offered by Play or a verified positive code for a specific build. The optional leading `--old-store` adds `old_store=1` for YouTube or Music. Check the downloaded manifest and libraries separately because this endpoint does not list the other files.

```sh
bash .agents/skills/download-apks/scripts/download_apk.sh com.reddit.frontpage latest "$output_apk"
bash .agents/skills/download-apks/scripts/download_apk.sh --old-store com.google.android.apps.youtube.music 0 "$output_apk"
bash .agents/skills/download-apks/scripts/download_apk.sh --old-store com.google.android.youtube 1561325177 "$output_apk"
```

### Verify either source

Read the downloaded APK's manifest to verify package, version name and version code. For a latest-version request, use the actual manifest version for the final filename and cache the mapping if it meets the rules above.

Use the base APK for fingerprint tests. When Play lists configuration splits, keep the matching splits outside `app/binaries/` if a complete install set is needed. Verify the manifest's split requirements and native libraries before treating any download as a fat APK. A `universal.txt` entry alone says nothing about the delivered files.

A cached mapping does not establish test coverage. Check the downloaded version names against the requested version matrix, then confirm those inputs in the fingerprint report.
