---
name: merge-upstream-patches
description: Start here for Morphe release syncs and bugs in NexAlloy's Morphe-derived patches. For bugs, check the previous port against upstream, compare official Morphe behavior, and look for an upstream dev fix.
---

# Merge upstream patches

Use this workflow in the NexAlloy repository. `morphe-patches` is a Git submodule: its `nexalloy` branch is the fork being merged, and its `upstream` remote points to MorpheApp. 
The ported code lives in `app/src/main/java/io/github/nexalloy/morphe`. 
The upstream patch sources live in `morphe-patches/patches/src/main/kotlin/app/morphe/patches`. 
Read `DEVELOPMENT.md` for this project's fingerprint and hook translation conventions; some paths in that guide still use the older `revanced-patches` name.

## Investigate a patch bug

1. Find the last sync that affected the patch and the exact upstream commit it merged. Compare that sync's upstream diff with the current NexAlloy port, accounting for later fixes. Trace the failing path for missed or mistranslated changes, including shared dependencies.
2. Check whether official Morphe patches from that release reproduce the same issue on the same app version and variant, with equivalent settings and the same trigger. Use the official release specified by the user when provided.
3. Check upstream dev commits and releases for a fix to that behavior. Use the comparison to decide whether to correct the local port or bring over an upstream fix. If official Morphe also reproduces the issue and dev has no fix, report that upstream status.

Consult [write-runtime-patches](../write-runtime-patches/SKILL.md) only if the identified fix needs a different Xposed hook strategy. For release syncs, follow the steps below.

## 1. Establish the version and baseline

- Identify the target Morphe patches release and its supported and experimental app versions. Reuse original APKs already supplied and obtain the specific missing versions needed for [verification](#4-verify) with [download-apks](../download-apks/SKILL.md).
- Check status in the root repository and both submodules, `morphe-patches` and `morphe-patches-library`. Preserve unrelated work. Verify their current commits, branches, and remotes, then fetch upstream tags and branch history to resolve the target versions.
- Identify each old submodule commit, its upstream baseline, and the exact target commit. Resolve the baseline from first-parent history and merge parents (`git log --first-parent`, `git show --no-patch --pretty=raw <merge>`, `git tag --points-at <merge>^2`). If the tag does not identify the baseline, use the actual upstream parent for the diff.
- Compare app targets across those upstream revisions. Follow [Retiring upstream versions](../test-fingerprints/SKILL.md#retiring-upstream-versions) to remove the version codes and local APKs for versions upstream dropped.
- On every sync, check the YouTube, YouTube Music and Reddit `RecommendedVersions` entries in [AppPatchInfo.kt](../../../app/src/main/java/io/github/nexalloy/AppPatchInfo.kt) against each app's `shared/Constants.kt` at the target release. Use the newest `AppTarget` with `isExperimental` absent or false for `stable` and the newest with `isExperimental = true` for `experimental`. Omit `experimental` if none is listed. Update stale values even if the target list was unchanged in this release. Preserve the exact upstream version string, including any variant suffix.
- Review the root repository's previous sync and subsequent port fixes, including changes ported ahead of upstream, and preserve them. Use existing pre-sync fingerprint results as the baseline for detecting regressions.
- Review the release notes and upstream commits between the baseline and target. Determine the library merge target from the version catalog after merging `morphe-patches`, as described below.

## 2. Merge upstream in the submodule

Read [Submodule integration rules](references/submodule-integration.md) before resolving either merge. Inspect each submodule's diff against its old upstream baseline for required extension adapters, including when the merge has no conflicts.

1. First merge the chosen upstream tag/commit into `morphe-patches` on its `nexalloy` branch and resolve the merge.
2. Read `[versions].morphe-patches-library` in the merged `morphe-patches/gradle/libs.versions.toml`. Use that declared version to identify the corresponding upstream tag/commit for `morphe-patches-library`.
3. Merge the specified library target into `morphe-patches-library` on its `nexalloy` branch if the target is absent from the current history.
4. Preserve both submodules' fork history and update their pointers in the root repository after the merges are resolved. Keep the upstream merges in the submodules.

Resolve changed upstream signatures and behavior together with the existing NexAlloy callback bridges, resource lookup, settings construction, and runtime adapters. Update the corresponding root-side consumers in the same sync. Verify the resulting fork changes against the new upstream parent as well as reviewing conflict resolutions.

## 3. Find patch changes to port

Compare the **old upstream baseline tag** with the **upstream commit merged in**. First inspect the full `git diff --name-status -M <old-tag> <new-upstream-commit>`, then inspect patch changes with the same command scoped to `patches/src/main/kotlin/app/morphe/patches`, from inside the submodule. Inspect the actual hunks for added, changed, deleted, and renamed files. Also inspect the library upstream delta, especially `extension-library`. Do not use the fork merge diff as the upstream change list: it also reflects local fork changes and conflict resolutions.

Group changed Kotlin files by the relevant leaf patch folder in the old and new upstream trees; include deleted and renamed folders. Inspect nearby `*Patch.kt`, `Fingerprints.kt`, dependencies, and changed shared code. Match each affected upstream patch to its implementation under `app/src/main/java/io/github/nexalloy/morphe` by behavior and references, not path alone. Include supported apps and shared dependencies beyond YouTube when they are affected.

For each upstream diff hunk, identify any existing NexAlloy port it affects, directly or through shared code or a dependency. Compare additions, removals, and changes against the local execution path, including upstream additions that need a new hook within an existing port. If the merged extension or library already implements the change, check that the local call reaches it under the expected conditions and passes the expected inputs. Check changed comments, including comment-only hunks, in [Verify](#4-verify).

Sync existing local ports and the shared dependencies and structural changes they need. Add independent patches only when requested. Within partial ports, leave the relevant Preferences commented out and put TODOs beside the missing behavior.

Trace changed extension APIs and shared helpers to their local adapters, callers, and registrations even if those local patch folders have no upstream diff. Review `FingerprintCompat.kt`, instruction helpers, preference models, app build inputs, and `app/src/main/res` when their contracts or resources change. Review fork-specific conflict resolutions separately because they can change behavior beyond the upstream diff.

### Sync patcher fingerprint APIs

Read `[versions].morphe-patcher` from the old and merged `morphe-patches/gradle/libs.versions.toml`. Compare the corresponding patcher versions' [Fingerprint.kt](https://github.com/MorpheApp/morphe-patcher/blob/main/src/main/kotlin/app/morphe/patcher/Fingerprint.kt) and [InstructionFilter.kt](https://github.com/MorpheApp/morphe-patcher/blob/main/src/main/kotlin/app/morphe/patcher/InstructionFilter.kt); resolve those links to the relevant tags or commits rather than assuming current `main` is the merge target. Their local counterparts are `app/src/main/java/io/github/nexalloy/morphe/FingerprintCompat.kt` and `InstructionFilter.kt`.

Review constructor/factory overloads, parameter types and defaults, nullability, comments, and query/matching semantics, including dynamic type and reference suppliers. Update the shared compatibility APIs before introducing per-patch workarounds for missing upstream forms. Preserve the local DexKit types and execution model: suppliers resolve lazily with the current `DexKitBridge`, query and instruction matching use consistent values, and singleton fingerprints/filters must not cache one APK's resolved values globally across bridges.

After adding API support, audit existing `findMethodDirect` wrappers and parameterized fingerprint factories. Migrate those now expressible directly to `Fingerprint` objects, updating imports and hook/member access. Preserve version, target-app, and abstract-method test annotations when moving getter declarations to objects. Keep direct finders where extracting a different member, filtering multiple matches, or other additional logic is still required.

### Port patch behavior

Port applicable changes using this repository's DexKit/Xposed conventions in `DEVELOPMENT.md`. Keep fingerprint selection, version conditions, injection point, hook behavior, and patch registration aligned with the merged upstream behavior. Remove or replace obsolete hooks when upstream removes or replaces their behavior. Keep any required fork integration changes in the submodules and the runtime port in the root repository; changing upstream patch sources alone does not update the runtime port. If an upstream change cannot be translated reliably, identify the exact patch and unresolved behavior.

For YouTube patch ports, read [YouTube porting rules](references/youtube-porting.md) for interface mappings and rules covering hook timing, scoped calls, fingerprint references, settings, and registration. Check each rule against the actual injection point; existing incomplete ports are not a reason to omit upstream behavior.

Consult [write-runtime-patches](../write-runtime-patches/SKILL.md) only when a specific upstream smali or bytecode edit needs a different Xposed hook strategy.

When using an APK comparison to resolve an unclear injection point or reproduce a reported issue, compare the original and Morphe-patched APKs of the same app version using `dexsql`. Use the target Morphe release and follow any source or patching method specified by the user. Locate the injected call or modified method and check that the local hook targets the equivalent method and timing.

## 4. Verify

For each affected app, run fingerprint tests on every version the target Morphe release lists as supported. If that release lists experimental versions, exercise the affected behavior on the newest of those versions with NexAlloy enabled on a physical device. This is the required app version coverage for the sync. Follow any additional reproduction targets the user specifies.

- Compare changed upstream comment hunks with the final source for each local counterpart, including comment-only changes. Confirm that applicable comments sit beside the corresponding hook, fingerprint, or TODO. Use the [comment alignment rules](references/youtube-porting.md#10-sync-upstream-comments-and-preserve-implementation-locations-and-progress-markers) for YouTube ports.
- Use [test-fingerprints](../test-fingerprints/SKILL.md) for APK naming, recursive input discovery, dot-prefixed exclusions, and focusing a run on one application.
- Build the integrated app with `./gradlew :app:assembleDebug` to check Kotlin, Java extension adapters, generated resources, and packaging together. Resolve failures caused by the sync; distinguish any existing environment or build failures.
- Run `./gradlew :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest` from the repository root. Confirm that each supported APK was tested. Check match counts, method and class identities, and skips for affected fingerprints and shared dependencies.
- Read the JSON written directly by `FingerprintsKtTest` at `app/build/reports/fingerprints/testDebugUnitTest.json`. Use `python .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py` for filtering. Read [Fingerprint result analysis](references/fingerprint-results.md) for the schema, matched members, skip reasons, and coverage limits. Do not reconstruct results from HTML/XML or console logs.
- When changing compatibility APIs or migrating finders, prefer exercising them through the migrated real fingerprints in the existing runner. If pre-sync JSON is available, compare it with the resulting JSON by APK and fingerprint, accounting for renames. Check full instruction matching as well as DexKit query selection.
- For ambiguous obfuscated classes or methods, inspect the same APK with `dexsql`: `dexsql tables --input <apk>` shows the schema; `dexsql query --input <apk> --sql "SELECT descriptor FROM classes WHERE descriptor LIKE 'Lcom/google/%' LIMIT 20"` locates candidates; `dexsql decode --input <apk> --class '<descriptor>'` or `--method '<descriptor>'` shows smali. Compare strings, calls, control flow, and target versions with the upstream fingerprint before adjusting a local matcher.
- Review status, `git diff --check`, and unresolved merge entries in the root repository and both submodules. Verify the root gitlinks and check the final diff against the upstream behavior changes, including hook registration, disabled Preferences, TODOs, and obsolete resource references.
- Put the merged versions, main changes, test results, and material gaps in a few lines in chat, with enough information to review the result directly. Use Markdown working notes in the ignored `build/` directory if helpful. Share a separate written report only if the user asks for one.
