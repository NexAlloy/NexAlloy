---
name: write-runtime-patches
description: Implement a known change to NexAlloy DexKit/Xposed hooks or fingerprints. Start with merge-upstream-patches for patch bug triage and Morphe release syncs. During those tasks use this skill only when the identified change needs a different Xposed hook strategy.
---

# Write runtime patches

Apply these conventions to local patches under `app/src/main/java/io/github/nexalloy/morphe`.
For a Morphe-derived patch bug or release sync, start with
[merge-upstream-patches](../merge-upstream-patches/SKILL.md). Consult this skill
after identifying a change that the existing Xposed hook approach cannot
reproduce. If the proposed fix needs a chain of obfuscated fields or methods
unique to NexAlloy, weigh its maintenance cost against the user-visible benefit.
Prefer an existing bridge when it covers the behavior. For a deferred feature,
follow the [TODO and Preference rules](../merge-upstream-patches/references/patch-porting.md#10-sync-upstream-comments-and-preserve-implementation-locations-and-progress-markers).
Ask the user early when the tradeoff is unclear. During a sync, use the merge workflow's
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

- Distinguish hook installation from execution. Put app-triggered work inside
  `before` or `after`. A scoped hook observes inner calls on the same thread
  while the outer method runs. Resolve the concrete implementation of an
  interface call and check for other calls in that scope.
- Trace the final instruction order when upstream prepends calls. Run callbacks
  in that order and feed each replacement into the next callback.
- In `after`, check `hasThrowable()` before casting a result. Preserve nulls and
  the host's array component type when adapting extension objects.
- Prefer a private copy of host data. If conversion requires temporarily changing
  shared storage, check concurrent access and restore the original in `finally`.
  For fixed-size batches, verify partial batches, early returns and exceptions.

## Keep matching declarative

- Prefer `Fingerprint`, `methodCall`, `fieldAccess`, and instruction locations over
  manual instruction offsets or register tracing. Extract `methodRef`, `fieldRef`,
  and `classRef` from `instructionMatches`.
- Modify the existing fingerprint directly when a small adaptation is sufficient.
  Mark local deviations with a short `// NexAlloy: ...` comment explaining why.
- Preserve upstream fingerprint names and explicit version branches. For a
  local split, use `Legacy` for the older shape when no upstream name exists.
  Declare the app's version check dependency before reading version flags.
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

Keep upstream instruction filters and locations. Calling a fingerprint returns
`match().method`. The same match supplies `instructionMatches` and `stringMatches`
on demand. DexKit derives indexed constraints from the instruction sequence.
Recheck extraction indices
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
