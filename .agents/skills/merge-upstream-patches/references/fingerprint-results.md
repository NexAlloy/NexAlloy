# Reading fingerprint test results

`FingerprintsKtTest` directly writes structured JSON while preserving its console and JUnit results. Run:

```sh
./gradlew :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest
```

The report is `app/build/reports/fingerprints/testDebugUnitTest.json`. Other Gradle test tasks use their task name as the filename. Read this JSON directly, or use the standard-library Python helper to filter results:

```sh
python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py
python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py --group 'layout.*' --details
python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py --fingerprint '*Fingerprint' --apk '*21.41.*' --format json
```

The optional positional argument selects another JSON report. `--group`, `--fingerprint`, and `--apk` accept case-sensitive glob patterns and can be repeated. Groups can be selected by their short display name or full package name. Finder getter names retain the test output's initial capital letter. `--details` includes matched members and skip reasons; JSON output always includes individual records.

## JSON contents

The versioned report records run timestamps, completion, APK paths, app names, actual manifest versions, and test groups identified by their full Kotlin package. Each group records its completion, unexpected group errors, and individual fingerprint/finder results. Each result includes its name, status, matched members as a list, execution time, skip reason, and exception details when applicable. `matches` uses Dalvik descriptors for DexKit classes, fields, and methods, falling back to string representations for other values. Console output retains the original readable member signatures.

- `matched`: the member actually executed and returned a non-null result. Lists must be nonempty. Match count is the length of `matches`; a match does not prove the intended injection point.
- `skipped`: the member was skipped with reason `skip_test`, `target_app`, or `version`. No skip counts as a pass.
- `unvalidated`: an execution returned `null`.
- `failed`: an execution raised an exception. Unexpected discovery or group setup failures are recorded separately on the group.

The helper adds `unobserved` when a fingerprint recorded for one APK is absent from another APK of the same app, or when a group contains no member results. An undiscovered member is not a pass. Full package names distinguish groups that share the same display name.

## Failure and coverage rules

The report is reset at the start of the parameterized test and written after the test class, including when fingerprint assertions fail. `complete` means all expected APKs initialized and all discovered groups finished; it does not mean every fingerprint passed. An interrupted run can leave an incomplete report, which the helper rejects. Check the timestamps against the run you requested. APK filenames unrecognized by the test factory are excluded from validation. `FilePathArgumentsProvider` also excludes paths containing hidden components; preserve those deliberate exclusions when checking coverage. Confirm added inputs through the report's APK paths and manifest versions.

The helper exits with status `0` when the selected results contain no failures or null results, `1` when either occurs, and `2` for invalid/incomplete reports or unmatched filters. Inspect skips and unobserved records to assess coverage. Preserve the Gradle outcome separately to assess build or infrastructure failures.

Use matched member identities for subsequent `dexsql` inspection. Keep patch-specific control-flow checks and comparisons with a patched APK of the same version in the individual task. No HTML, XML, console parsing, or APK-order inference is needed.

For failures across multiple APKs, group them by fingerprint and inspect shared parent fingerprints or finders before treating dependent failures as separate defects. Compare local constraints with the corresponding upstream alternatives, then inspect failing APKs for missing signatures, unstable method names, or overly broad parent queries. After a fix, rerun the available relevant APKs and verify the final finders and their dependent groups, including both older and newer signatures.

After changing the helper, run:

```sh
python -B -m unittest discover -s .agents/skills/merge-upstream-patches/scripts -p 'test_*.py'
```
