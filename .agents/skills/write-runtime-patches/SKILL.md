---
name: write-runtime-patches
description: Implement a known change to NexAlloy DexKit/Xposed hooks or fingerprints. Start with merge-upstream-patches for patch bug triage and Morphe release syncs. During those tasks use this skill only when the identified change needs a different Xposed hook strategy.
---

# Write runtime patches

Apply these conventions to local patches under `app/src/main/java/io/github/nexalloy/morphe`.
For a Morphe-derived patch bug or release sync, start with
[merge-upstream-patches](../merge-upstream-patches/SKILL.md). Consult this skill
after identifying a change that the existing Xposed hook approach cannot
reproduce. During a sync, use the merge workflow's
[verification scope](../merge-upstream-patches/SKILL.md#4-verify).

Read [DEVELOPMENT.md](../../../DEVELOPMENT.md) for the repository's APIs and
[test-fingerprints](../test-fingerprints/SKILL.md) when preparing APK inputs and
running matching tests. Use the current compatibility APIs
and nearby ports when older examples in the development guide differ.

## Establish the behavior

Use the relevant upstream implementation to trace the selected instruction, the
value it consumes or produces, and the intended call scope. Check the original
APK's bytecode and use runtime logs to confirm that the chosen hook reaches the
intended path.

Prefer a business method or the producer of the required value as the injection
point. Preserve upstream timing, conditions, and value flow when choosing an
alternative. Avoid a shared low-level method that the hook callback itself can
call, since that can cause re-entry. For a single call site inside an outer method,
use `scopedHook` and restrict the receiver when the target has other uses in that
scope. Preserve meaningful null and exception behavior.

## Keep matching declarative

- Prefer `Fingerprint`, `methodCall`, `fieldAccess`, and instruction locations over
  manual instruction offsets or register tracing. Extract `methodRef`, `fieldRef`,
  and `classRef` from `instructionMatches`.
- Modify the existing fingerprint directly when a small adaptation is sufficient.
  Mark local deviations with a short `// NexAlloy: ...` comment explaining why.
- When old and new structures differ substantially, split them into separate
  fingerprints. Append `Legacy` to the older fingerprint's name and select the
  branch through the existing `VersionCheck` flags. Declare the patch's dependency
  on `VersionCheck` before reading those flags.
- Verify the version boundary using APKs immediately below and at or above it.
  Do not infer a cutoff from a gap in available samples. If variants of the same
  version differ, a version flag alone is insufficient; use a focused structural
  fallback for that case.
- Expose fixed fields with distinct roles through separate `findFieldDirect`
  finders. Use a field-list finder for an actual collection, not a fixed receiver
  path. Use direct finders when deriving a target from a match or combining
  queries. If a `Fingerprint` already identifies the target method, expose the
  fingerprint itself as an object or a named `val`. Call `Name()` for `MethodData`
  in a DexKit context. Resolve a named `val` with `::Name.method` in a patch so
  each property has its own cache key, including instances of the same class.
- Keep the implementation small. Avoid target-wrapper objects and repeated
  validation checks when matched references already provide the required data.
  Retain conditions needed for correct runtime scope, receivers, and results.

Use `@StrictQuery` when instruction order or distance disambiguates multiple
query candidates. Call the fingerprint directly for the unique method. Use
`match()` or `instructionMatches` when you need to inspect the matched instructions
or validate their sequence even for a single candidate. Recheck extraction indices
after changing filters. Version-gate fingerprints and their final finders consistently
with `@RequireAppVersion` and `@get:RequireAppVersion` so tests execute the applicable
branch rather than treating an incompatible branch as a regression.

## Verify the final targets and runtime

Build with `./gradlew :app:assembleDebug`, then follow
[test-fingerprints](../test-fingerprints/SKILL.md) to verify the final targets on
applicable versions, including both sides of every changed version branch.

When device validation is requested, install the debug build, reproduce the
trigger, and capture logs. Confirm that the intended version branch and hook
targets actually loaded. Distinguish matching, startup stability, and feature
behavior in the result; startup alone does not verify a gesture or other feature.
