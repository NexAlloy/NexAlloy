# Reading fingerprint test results

`FingerprintsKtTest` directly writes structured JSON while preserving its console and JUnit results. Run:

```sh
./gradlew :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest
```

The report is `app/build/reports/fingerprints/testDebugUnitTest.json`. Other Gradle test tasks use their task name as the filename. Read this JSON directly, or use the standard-library Python helper to filter results:

```sh
python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py
python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py --group 'layout.*' --details
python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py --fingerprint 'PlayerParameterBuilder*Fingerprint' --apk 'com.google.android.youtube-*' --format json
```

The optional positional argument selects another JSON report. `--group`, `--fingerprint`, and `--apk` accept case-sensitive glob patterns and can be repeated. Groups can be selected by their short display name or full package name. Finder getter names retain the test output's initial capital letter. `--details` includes matched members and skip reasons; JSON output always includes individual records.

## JSON contents

The report records run timestamps, completion, APK paths, app names, versions, and test groups identified by their full Kotlin package. [ApkContext](../../../../app/src/test/java/io/github/nexalloy/ApkContext.kt) strips the first hyphen and everything after it from the manifest version name. For example, `21.51.366-BETA` appears as `21.51.366` in `version`. Use the `apk` path and verified manifest version name and code to identify each build, including multiple codes for the same version name.

Each group records its completion, unexpected group errors, and individual fingerprint/finder results. Each result includes its name, status, matched members as a list, execution time, skip reason, and exception details when applicable. `matches` uses Dalvik descriptors for DexKit classes, fields, and methods, falling back to string representations for other values. Console output retains the original readable member signatures.

- `matched`: the member actually executed and returned a non-null result. Lists must be nonempty. Match count is the length of `matches`; a match does not prove the intended injection point.
- `skipped` records `skip_test`, `target_app`, or `version` for annotation checks. When a finder throws `FingerprintNotApplicableException`, [the runner](../../../../app/src/test/java/io/github/nexalloy/FingerprintsKtTest.kt) uses the exception message as the reason. Check that the skip is expected for that APK and verify the active alternative. No skip counts as a pass.
- `unvalidated`: an execution returned `null`.
- `failed`: an execution raised an exception. Unexpected discovery or group setup failures are recorded separately on the group.

The helper adds `unobserved` when a fingerprint recorded for one APK is absent from another APK of the same app, or when a group contains no member results. An undiscovered member is not a pass. Full package names distinguish groups that share the same display name.

## Check discovery and regressions

1. Check the expected packages and final finders against the source. [FingerprintsKtTest](../../../../app/src/test/java/io/github/nexalloy/FingerprintsKtTest.kt) discovers packages from files named `Fingerprints.kt` under the app directory. It also scans `shared` for YouTube and YouTube Music. It reads top-level finder and fingerprint getters from `FingerprintsKt` and scans the package for fingerprint objects. A helper factory alone has no test entry.
2. For an empty group or missing member, check the source path, package, getter visibility, annotations and compiled classes. If a file was added during a run, the runner can see its directory before its classes are built. Rerun with the final sources. The helper cannot flag a finder missing on every APK unless you explicitly filter for it.
3. Compare the same APK, full package and finder across runs. Account for renames, splits and removals. Check descriptor identities and counts, including a previous match that now skips. For changed targets, verify the actual branch, receiver and value flow in the APK. A method with the right signature can still belong to a different branch.

## Failure and coverage rules

The report is reset at the start of the parameterized test and written after the test class, including when fingerprint assertions fail. `complete` covers the APKs discovered by the runner and their test groups. Check the timestamps and compare the reported paths with the required version matrix. APK filenames unrecognized by the test factory and paths with hidden components are excluded from validation. Preserve deliberate exclusions and report any missing required inputs. The helper rejects incomplete reports.

The helper exits with status `0` when the selected results contain no failures or null results, `1` when either occurs, and `2` for invalid/incomplete reports or unmatched filters. Inspect skips and unobserved records to assess coverage. Preserve the Gradle outcome separately to assess build or infrastructure failures.

Use matched member identities for subsequent `dexsql` inspection. Keep patch-specific control-flow checks and comparisons with a patched APK of the same version in the individual task. No HTML, XML, console parsing, or APK-order inference is needed.

For failures across multiple APKs, group them by fingerprint and inspect shared parent fingerprints or finders before treating dependent failures as separate defects. Compare local constraints with the corresponding upstream alternatives, then inspect failing APKs for missing signatures, unstable method names, or overly broad parent queries. After a fix, rerun the available relevant APKs and verify the final finders and their dependent groups, including both older and newer signatures.

After changing the helper, run:

```sh
python -B -m unittest discover -s .agents/skills/merge-upstream-patches/scripts -p 'test_*.py'
```
