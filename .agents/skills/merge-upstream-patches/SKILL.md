---
name: merge-upstream-patches
description: Sync Morphe releases, audit existing NexAlloy ports, or investigate a Morphe-derived patch bug. Compare complete patches, their shared dependencies and their runtime behavior with the requested upstream revision.
---

# Merge upstream patches

Use this workflow in the NexAlloy repository. The `morphe-patches` submodule tracks the fork on `nexalloy` and MorpheApp on the `upstream` remote.
The ported code lives in `app/src/main/java/io/github/nexalloy/morphe`.
The upstream patch sources live in `morphe-patches/patches/src/main/kotlin/app/morphe/patches`.
Read [DEVELOPMENT.md](../../../DEVELOPMENT.md) and the [patch porting rules](references/patch-porting.md) before porting changes.

## Audit existing ports

For a standalone review, use the requested revision or the Morphe revision already integrated in the fork. Check the fork's extension changes where they affect local hooks. Leave the submodule revisions in place. For a release sync, start with [the release baseline](#1-establish-the-version-and-baseline).

1. For a full audit, inventory the requested app directories and their shared dependencies, including files unchanged in the last release. Trace the app's patch list through `dependsOn` and callback registrations. Cross-check that path against local declarations, disabled dependencies, commented Preferences and TODOs. This catches implementations that exist but never run.
2. For each existing port, [compare the complete patch](#compare-each-affected-patch-in-full) against its upstream counterpart, including newly extracted helpers. Distinguish missing parts of existing features from independent upstream patches outside the request.
3. When reviewing in parallel, assign shared files to one owner and coordinate changes to shared interfaces. Keep checkpoint commits buildable by including the dependencies and resources their callers need.
4. After the last edits, build the combined tree and [verify the affected apps](../test-fingerprints/SKILL.md#run-and-verify-coverage). Check both apps when a shared YouTube and Music hook changes. Report deferred behavior and distinguish fingerprint results from device checks.

## Investigate a patch bug

1. Find the last sync that affected the patch and the exact upstream commit it merged. Compare that sync's upstream diff with the current NexAlloy port, accounting for later fixes. Trace the failing path for missed or mistranslated changes, including shared dependencies.
2. Check whether official Morphe patches from that release reproduce the same issue on the same app version and variant, with equivalent settings and the same trigger. Use the official release specified by the user when provided.
3. Check upstream dev commits and releases for a fix to that behavior. Use the comparison to decide whether to correct the local port or bring over an upstream fix. If official Morphe also reproduces the issue and dev has no fix, report that upstream status.

Consult [write-runtime-patches](../write-runtime-patches/SKILL.md) only if the identified fix needs a different Xposed hook strategy. For release syncs, follow the steps below.

### Latest YouTube and YouTube Music fingerprint failures

For each failure on the latest APK, identify the exact upstream Morphe revision NexAlloy is based on for the run. During a sync, use the upstream revision being integrated. Reproduce with official Morphe on the same original APK, version code, variant and affected patch. Check that the corresponding path actually ran, including cases where NexAlloy needs a runtime fingerprint for an upstream resource edit.

- If the baseline handles the same operation successfully, fix the NexAlloy port and rerun the full fingerprint matrix. This applies even when Morphe has not listed the app version yet.
- If the baseline also fails, check current upstream `dev` and release tags for a fix or adaptation covering that failure. If a dev release already contains it, identify that release and follow the requested sync target.
- If a fix is on `dev` but has no dev release yet, report the commit and affected versions and finish the other checks. Leave the fix upstream unless the user explicitly requests a `dev` merge or cherry-pick.
- If upstream still fails with no fix, report it and leave that failure for upstream. If the comparison is inconclusive, describe the missing evidence. Keep the latest APK in the tests and report any unresolved failures.

## 1. Establish the version and baseline

- Identify the target Morphe patches release and its supported and experimental app versions. Reuse original APKs already supplied and obtain the specific missing versions needed for [verification](#4-verify) with [download-apks](../download-apks/SKILL.md).
- Check status in the root repository and both submodules, `morphe-patches` and `morphe-patches-library`. Preserve unrelated work. Verify their current commits, branches, and remotes, then fetch upstream tags and branch history to resolve the target versions.
- Identify each old submodule commit, its upstream baseline, and the exact target commit. Resolve the baseline from first-parent history and merge parents (`git log --first-parent`, `git show --no-patch --pretty=raw <merge>`, `git tag --points-at <merge>^2`). If the tag does not identify the baseline, use the actual upstream parent for the diff.
- Compare app targets across those upstream revisions. Refresh the latest YouTube and YouTube Music versions before applying [Retiring upstream versions](../test-fingerprints/SKILL.md#retiring-upstream-versions), even when the upstream lists are unchanged.
- On every sync, check the YouTube, YouTube Music and Reddit `RecommendedVersions` entries in [AppPatchInfo.kt](../../../app/src/main/java/io/github/nexalloy/AppPatchInfo.kt) against each app's `shared/Constants.kt` at the target release. Use the newest `AppTarget` with `isExperimental` absent or false for `stable` and the newest with `isExperimental = true` for `experimental`. Omit `experimental` if none is listed. Update stale values even if the target list was unchanged in this release. Preserve the exact upstream version string, including any variant suffix.
- Use existing pre-sync fingerprint results as the baseline for detecting regressions.
- Review the release notes and upstream commits between the baseline and target. Determine the library merge target from the version catalog after merging `morphe-patches`, as described below.

## 2. Merge upstream in the submodule

Read [Submodule integration rules](references/submodule-integration.md) before resolving either merge. Inspect each submodule's diff against its old upstream baseline for required extension adapters, including when the merge has no conflicts.

1. First merge the chosen upstream tag/commit into `morphe-patches` on its `nexalloy` branch and resolve the merge.
2. Read `[versions].morphe-patches-library` in the merged `morphe-patches/gradle/libs.versions.toml`. Use that declared version to identify the corresponding upstream tag/commit for `morphe-patches-library`.
3. Merge the specified library target into `morphe-patches-library` on its `nexalloy` branch if the target is absent from the current history.
4. Preserve both submodules' fork history and update their pointers in the root repository after the merges are resolved. Keep the upstream merges in the submodules.

Resolve changed upstream signatures and behavior together with the existing NexAlloy callback bridges, resource lookup, settings construction, and runtime adapters. Update the corresponding root-side consumers in the same sync. Verify the resulting fork changes against the new upstream parent as well as reviewing conflict resolutions.

## 3. Port and verify each affected patch

### Identify affected ports before editing

Use the upstream diff to find affected patches. Use the complete target source and the [patch porting rules](references/patch-porting.md) to decide whether each port is correct, even when it initially appears to need no local edits.

1. In each submodule, inspect `git diff --name-status -M <old-upstream-commit> <target-upstream-commit>` and the actual hunks. In `morphe-patches`, also inspect the diff scoped to `patches/src/main/kotlin/app/morphe/patches`. Include additions, deletions, moves, and comment-only changes. Review fork adaptations and conflict resolutions separately.
2. For every hunk, find the affected existing ports by behavior and references in both trees. A patch may span several folders, and one file may serve several patches. Follow shared fingerprints, extensions, library changes (especially `extension-library`), settings, and resources to their local consumers, adapters, and registrations. Include consumers whose own files have no diff when their behavior or contract is affected.
3. Keep a working list of those ports and their upstream and local entry points. Include partial ports, changes already handled by a merged extension, and any additional patches touched while implementing or testing the sync. For deleted or moved code, locate the old callers and the replacement, if any. Add independent new patches only when requested.

Review `FingerprintCompat.kt`, instruction helpers, preference models, app build inputs, and `app/src/main/res` when their contracts or resources change.

### Sync patcher fingerprint APIs

Read `[versions].morphe-patcher` from the old and merged `morphe-patches/gradle/libs.versions.toml`. Compare the corresponding patcher versions' [Fingerprint.kt](https://github.com/MorpheApp/morphe-patcher/blob/main/src/main/kotlin/app/morphe/patcher/Fingerprint.kt) and [InstructionFilter.kt](https://github.com/MorpheApp/morphe-patcher/blob/main/src/main/kotlin/app/morphe/patcher/InstructionFilter.kt); resolve those links to the relevant tags or commits rather than assuming current `main` is the merge target. Their local counterparts are `app/src/main/java/io/github/nexalloy/morphe/FingerprintCompat.kt` and `InstructionFilter.kt`.

Review constructor/factory overloads, parameter types and defaults, nullability, comments, and query/matching semantics, including dynamic type and reference suppliers. Update the shared compatibility APIs before introducing per-patch workarounds for missing upstream forms. Preserve the local DexKit types and execution model: suppliers resolve lazily with the current `DexKitBridge`, query and instruction matching use consistent values, and singleton fingerprints/filters must not cache one APK's resolved values globally across bridges.

After adding API support, audit existing `findMethodDirect` wrappers and parameterized fingerprint factories. Migrate those now expressible directly to `Fingerprint` objects, updating imports and hook/member access. Preserve version, target-app, and abstract-method test annotations when moving getter declarations to objects. Keep direct finders where extracting a different member, filtering multiple matches, or other additional logic is still required.

### Compare each affected patch in full

For every port on the working list, read the complete target and local `*Patch.kt`, `Fingerprints.kt`, and related implementation files side by side. Include unchanged sections and older version branches. Port applicable changes, including new hooks within existing patches, and fix pre-existing violations of the [patch porting rules](references/patch-porting.md) in those patches. Preserve necessary runtime adaptations.

1. Walk the target source in order. Map each dependency, setting, registration, and injection to the local execution path. Follow every branch through its fingerprint, captured member, hook timing, scope, arguments, and result. When a guard changes, check the entire `if`/`else` chain. For behavior supplied by a merged extension, confirm the local call reaches it with the expected inputs.
2. Walk the local implementation back to upstream. Remove stale hooks, finders, settings, and registrations. Check declaration order, preference grouping and arguments, comments, and regions throughout the patch. If part of a feature remains unimplemented, retain the upstream description, add a TODO at the missing step, and comment out the complete associated Preference. Report the exact patch and any behavior that cannot be translated reliably.
3. Keep fork integrations in the submodules and runtime hooks in the root repository. For each affected app, follow registrations through to the code that consumes them. Check the final callback order, when settings are built, and whether the app installs the shared hook. Recheck the same path in sibling apps when a shared contract changes.

When a bytecode edit needs a different Xposed strategy, weigh the benefit against the cost of maintaining code unique to NexAlloy. Use [write-runtime-patches](../write-runtime-patches/SKILL.md) for a small, verifiable adaptation. If reproducing the edit would require fragile hooks or extensive tracking of obfuscated internals, consider leaving a TODO at the upstream implementation point with the reason and the complete unsupported Preference commented out. When the tradeoff is unclear, ask the user about that feature early and continue independent work.

When using an APK comparison to resolve an unclear injection point or reproduce a reported issue, compare the original and Morphe-patched APKs of the same app version using `dexsql`. Use the target Morphe release and follow any source or patching method specified by the user. Locate the injected call or modified method and check that the local hook targets the equivalent method and timing.

## 4. Verify

For every affected Morphe app, including Reddit, run fingerprint tests on **all supported and experimental versions** in the target revision. For YouTube and YouTube Music, also test the **current latest version, including Beta**, even when unlisted. Investigate [latest-version failures](#latest-youtube-and-youtube-music-fingerprint-failures) individually.

If the release lists experimental versions, exercise the affected behavior on the newest experimental version with NexAlloy enabled on a physical device. Follow any additional reproduction targets the user specifies.

- Revisit the working list against the final source, including ports with no local diff. For each port, confirm the implementation, explain why the existing code already covers it, or report the remaining gap. Check [comment alignment](references/patch-porting.md#10-sync-upstream-comments-and-preserve-implementation-locations-and-progress-markers) and order alongside the corresponding hooks, fingerprints, and TODOs.
- Use [test-fingerprints](../test-fingerprints/SKILL.md) for APK naming, recursive input discovery, dot-prefixed exclusions, and focusing a run on one application.
- Build the integrated app with `./gradlew :app:assembleDebug` to check Kotlin, Java extension adapters, generated resources, and packaging together. Resolve failures caused by the sync; distinguish any existing environment or build failures.
- Run `./gradlew :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest` from the repository root. Confirm every required APK appears in the report. For each affected branch, compare the final hook targets with the intended upstream members on that APK. A list can be `matched` while including extra methods. Check every descriptor and the expected count, including unchanged results, and investigate unexpected skips or missing finders.
- Read the JSON written directly by `FingerprintsKtTest` at `app/build/reports/fingerprints/testDebugUnitTest.json`. Use `python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py` for filtering. Read [Fingerprint result analysis](references/fingerprint-results.md) for the schema, matched members, skip reasons, and coverage limits. Do not reconstruct results from HTML/XML or console logs.
- Compare available baseline and final reports by APK, package and finder. Account for changed targets, lost matches and renamed or split finders. Check full instruction matching as well as DexKit query selection. For changes to callbacks, settings or resources, verify the affected behavior separately and state any runtime checks left open.
- For ambiguous obfuscated classes or methods, inspect the same APK with `dexsql`: `dexsql tables --input <apk>` shows the schema; `dexsql query --input <apk> --sql "SELECT descriptor FROM classes WHERE descriptor LIKE 'Lcom/google/%' LIMIT 20"` locates candidates; `dexsql decode --input <apk> --class '<descriptor>'` or `--method '<descriptor>'` shows smali. Compare strings, calls, control flow, and target versions with the upstream fingerprint before adjusting a local matcher.
- Review status, `git diff --check`, and unresolved merge entries in the root repository and both submodules. Verify the root gitlinks and check the final diff against the upstream behavior changes, including hook registration, disabled Preferences, TODOs, and obsolete resource references.
- Put the merged versions, main changes, test results, and material gaps in a few lines in chat, with enough information to review the result directly. Use Markdown working notes in the ignored `build/` directory if helpful. Share a separate written report only if the user asks for one.
