---
name: test-fingerprints
description: Run NexAlloy multi-version fingerprint tests, organize and select APK inputs in app/binaries, and verify matched targets and coverage from the JSON report.
---

# Test fingerprints

Use the existing APK-based `FingerprintsKtTest` to validate fingerprint and final
finder matches across the relevant application versions.

## APK inputs

`app/binaries/` contains local original APK inputs for `FingerprintsKtTest`.
The app module runs the test with `binaries/` as the input path relative to its
working directory. APKs are ignored by Git; use ignored `captures/` for logs and
temporary inspection output. Keep patched comparison APKs outside the active
test input tree.

Obtain missing original APKs for the versions in scope with
[download-apks](../download-apks/SKILL.md). For upstream syncs, use the
[version coverage defined by merge-upstream-patches](../merge-upstream-patches/SKILL.md#4-verify).

## Retiring upstream versions

During a Morphe sync, compare the app's `AppTarget` versions in
`patches/src/main/kotlin/app/morphe/patches/<app>/shared/Constants.kt` at the
previous upstream baseline and the target release. Keep versions on either the
supported or experimental list, including those that change categories or
remain listed for older Android releases. Retire versions dropped from both
lists, subject to the latest-version rule below.

For X, use Piko's [NewX targets](../../../piko/patches/src/main/kotlin/app/crimera/patches/newx/utils/Constants.kt) for the supported and experimental lists.

For YouTube, YouTube Music and X, also keep each app's current latest version,
including Beta, even if it fails fingerprint tests. On every refresh, including
between syncs, [compare APKMirror, user-provided versions and Google Play](../download-apks/SKILL.md#find-the-latest-version).
Verify the new APK before moving the [`; latest` marker](../download-apks/SKILL.md#track-the-latest-version) by hand or retiring the
previous latest. A marker change alone does not establish that a version is retired.
Remove the previous latest only if it is absent from both upstream lists, even
if it was never listed. If the latest lookup fails or returns an older build,
keep the last verified latest until a newer version is confirmed.

For each retired version, remove all of its version codes across ABI files in
`.agents/skills/download-apks/version-codes/<package>/` and its matching APKs
under `app/binaries/`, including inactive variants. Verify the package and exact
version name before deleting. Report the removals with the sync.

## File names and application folders

The APK's **file name must start with a recognized package name**. The test uses
this prefix to select the application's fingerprints, independently of the
containing folder:

| File name prefix | Application |
| --- | --- |
| `com.google.android.youtube` | YouTube |
| `com.google.android.apps.youtube.music` | YouTube Music |
| `com.reddit.frontpage` | Reddit |
| `com.zhiliaoapp.musically`, `com.ss.android.ugc.trill` | TikTok |
| `com.twitter.android` | X (Twitter) |
| `com.google.android.googlequicksearchbox` | Google (Discover) |
| `com.google.android.gm` | Gmail |
| `com.google.android.apps.photos` | Google Photos |
| `com.microblink.photomath` | Photomath |
| `com.strava` | Strava |
| `com.alltrails.alltrails` | AllTrails |
| `com.soundcloud.android` | SoundCloud |
| `ch.protonvpn.android` | Proton VPN |
| `com.instagram.android` | Instagram |
| `com.instagram.barcelona` | Threads |
| `com.facebook.orca` | Messenger |
| `com.facebook.katana` | Facebook |
| `com.zing.zalo` | Zalo |

The table is `FingerprintTestReport.testApps`, which also names each app's fingerprint source
folders. Every `*Fingerprints.kt` file under those folders is tested. TikTok ships most
of its code in the `df_a_dex` split, so test a single APK that holds the dex files of
`base.apk` and `df_a_dex.apk` together (append the split's `classesN.dex` after the base ones).

Use descriptive names such as `<package>-<versionName>-<versionCode>.apk`. Only the package prefix is required for routing. Renaming
a file cannot add support for an application absent from the routing table.

Prefer a separate folder for each application, named after its package. Discovery
is recursive, so subfolders are also supported. Keep only APKs
in visible input paths: the input provider enumerates regular files without an
`.apk` extension filter, so visible notes or other non-APK files can break setup.

## Excluding inputs and focusing one application

Any file or folder whose name starts with `.` is excluded. The rule applies to
every component of the relative path at any depth:

- Prefix a file name with `.` to exclude one APK.
- Prefix a folder name with `.` to exclude all its descendants.
- Put inactive APKs in a `.disabled/` subfolder to leave the rest of an app active.

To test one application, pass its package name from the table above:

```sh
./gradlew :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest -PfingerprintApp=com.zing.zalo
```

The report then holds that application only. Run without the property before you call a change done.

You can also hide the other application folders with `.`. For example, this layout tests only the
visible YouTube APKs:

```text
app/binaries/
  com.google.android.youtube/
    com.google.android.youtube-<versionName>-<versionCode>.apk
    .disabled/
      com.google.android.youtube-<inactiveVersion>-<versionCode>.apk
  .com.google.android.apps.youtube.music/
    com.google.android.apps.youtube.music-<versionName>-<versionCode>.apk
  .com.reddit.frontpage/
    com.reddit.frontpage-<versionName>-<versionCode>.apk
```

Confirm the intended
APKs appear in `app/build/reports/fingerprints/testDebugUnitTest.json`.

For each affected app, including Reddit, confirm every supported and experimental
version against the report's actual inputs. For YouTube, YouTube Music and X,
also confirm the current latest APK (including Beta).
Check the APK filename and version code when the reported version omits a suffix.
For YouTube Music, one `arm64-v8a` APK per version name is sufficient.
Follow the [latest-version failure rules](../merge-upstream-patches/SKILL.md#latest-youtube-and-youtube-music-fingerprint-failures)
for each failed fingerprint on the latest YouTube or YouTube Music APK.
For X, compare failures with the integrated Piko revision and fix local porting
errors. Report upstream gaps. The user decides when to adapt X or merge Piko
case by case, with no fixed wait for a dev release.

The input discovery and application routing are implemented in
[FilePathArgumentsProvider.kt](../../../app/src/test/java/io/github/nexalloy/FilePathArgumentsProvider.kt)
and [FingerprintTestReport.kt](../../../app/src/test/java/io/github/nexalloy/FingerprintTestReport.kt).

## Run and verify coverage

Keep a copy of a relevant baseline JSON under the ignored `build/` directory
before another run replaces it. When edits overlap a build, rerun on the
combined tree once the affected sources are in place.

Run from the repository root; use `.\gradlew.bat` on Windows:

```sh
./gradlew :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest
```

Read `app/build/reports/fingerprints/testDebugUnitTest.json` directly, or filter it
with the existing helper:

```sh
python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py --group '<package-or-group-glob>' --details
```

Read the [fingerprint result analysis rules](../merge-upstream-patches/references/fingerprint-results.md)
for the report schema, filter options, and coverage checks.

Check the affected final finders and their dependencies on every relevant active
APK. Inspect the actual matched method, field, and class identities, not just test
counts. A skipped, undiscovered, or null result is not a validated match. For
version-specific branches, check matches on both sides of the boundary within
the versions in scope. Report missing coverage for those versions.

Check newly added or moved finders by name and full package. A green task can
include an empty group. A finder missing from every APK can escape comparison
across APKs. Use the [discovery checks](../merge-upstream-patches/references/fingerprint-results.md#check-discovery-and-regressions)
to distinguish missing coverage from an intentional removal.

When the report gives `reason: version`, name the affected fingerprint or feature
and its version range. This skip applies only to that check. Keep testing the
other applicable fingerprints on the APK. Never infer retirement from a skip.

Reuse the general multi-version runner. Follow [AGENTS.md](../../../AGENTS.md).
Never stage or commit new test files or test cases. Delete temporary tests after verification.

Fingerprint matching does not establish runtime correctness.
