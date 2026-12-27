---
name: write-runtime-patches
description: Implement or optimize NexAlloy DexKit/Xposed hooks and fingerprints, including high-frequency callbacks implicated in UI jank. Start with merge-upstream-patches for Morphe patch bug triage and release syncs.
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

Prefer an existing dispatcher or a feature-specific method that produces or
consumes the value. Preserve upstream timing, conditions, value flow, nulls and
exceptions. Avoid hooking a low-level method the callback can re-enter.
If no narrower hook preserves the behavior of a single call site, consider
`scopedHook`. Check the receiver or arguments to distinguish other calls
within the same scope.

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

## Check the cost of a hook

- Check the resolved member's `declaringClass` on each APK. A player can inherit
  `ViewGroup.dispatchTouchEvent`. Even with a receiver guard or `scopedHook`,
  every caller still crosses the Xposed bridge. Watch shared getters, touch,
  layout, drawing, collection operations and protobuf builders.
- If a getter feeds a branch, trace both outcomes before moving the hook.
  When moving a superclass hook to the subclass exit, check all return paths
  and any state cached after the superclass call.
- Count registrations per resolved member, including loops and delegating
  overloads. Reuse dispatchers such as YouTube's `insertLiteralOverride`. Filter
  by ID before checking caller state. Preserve priority, callback order, nested
  scopes, thread isolation and exceptions.
- Before dropping a fallback reader, trace the ID at each direct call across
  all DEX files. A caller may use both readers. Cache the IDs per APK and keep
  the fallback when resolution is ambiguous.
- Skip a callback only if it has no effect for the lifetime of the process.
  Check startup side effects and settings that can change without a restart.
  Keep any shared hook needed by other callbacks. For deferred hooks, test
  first use and re-entry.
- Resolve members and argument positions once. Avoid allocations, logging and
  serialization before the guard. A libxposed interceptor can read `getArg`
  without copying the argument array. Call `proceed` once on pass-through.
- In a diagnostic build, count host calls, callback invocations and useful hits
  separately. Compare an unhooked method, a pass-through hook and the real
  handler. Check for other registrations. Timing just the handler misses bridge
  costs. Timing the whole chain includes the original method and nested calls.
- Test changes individually and together. Reverse the run order, keep the UI
  constant and verify the affected phase and jank with uninstrumented release
  builds and a module-off baseline. For YouTube, use
  [measure-youtube-jank](../measure-youtube-jank/SKILL.md).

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
