# Patch porting rules

Use these rules to translate upstream Morphe bytecode patches into NexAlloy runtime hooks for all supported apps and shared dependencies. Apply app-specific examples only where the corresponding API or version convention exists.

## 1. Reuse extensions and translate patch execution

`app/build.gradle.kts` already includes the submodules' extension Java/Kotlin and proto sources in the app build. Implementations, settings, and filters under `app.morphe.extension.*` can be referenced directly without copying them.

Translate upstream `bytecodePatch { execute { ... } }` to `io.github.nexalloy.patch { ... }`, placing hook installation and callback registration in the local patch body.
Use this repository's equivalents for upstream `app.morphe.patches.*` patch dependencies and settings models, and for `app.morphe.patcher.*` fingerprint APIs. Map upstream `execute`, `finalize`, smali injection, and resource processing stages used to modify APKs to local build tasks or runtime entry points.

## 2. Derive hook arguments, results, and timing from register data sources

First determine whether the upstream injection point uses an argument, a call result, a field, or a local variable, then choose the hook. Common mappings:

| Upstream injection behavior | Local equivalent |
| --- | --- |
| Read or rewrite arguments at method entry | Read or write `it.args[n]` in `before` |
| Transform the original method's return value through an extension | Transform and assign `it.result` in `after` |
| Pass a call's `move-result` to an extension | Hook the called method's `after`, read `it.result`, and restrict the call scope if needed |
| Execute `return-void` when a condition holds, otherwise continue the original method | Set `it.result = null` in `before` under the same condition |
| Replace the entire original method with a constant return or no operation | Use `returnConstant` / replacement APIs |

For instance methods, smali `p0` corresponds to `it.thisObject`. Xposed puts explicit parameters in `it.args` in declaration order. Count each parameter once, including wide values. Obtain method call results from `it.result`.

Derive callback order from the instructions the app executes. Repeated insertions at index zero run in reverse insertion order. In [the player response hook](../../../../app/src/main/java/io/github/nexalloy/morphe/youtube/video/playerresponse/PlayerResponseMethodHookPatch.kt), upstream reverses each group before prepending it. Xposed calls the groups directly, so preserve registration order within each group and pass each transformed value to the next callback.

Use constant return APIs according to upstream's current conditions: if upstream returns early only when a setting is enabled, the local hook must preserve that condition.

For injection points inside a method, check when values are produced and consumed. Hook the corresponding getter, setter, or child method to obtain the target value. If the hook also affects other branches, add conditions equivalent to the original injection point.

When comparing a patched APK, recheck the register contents at the actual injected call. Local variable names and apparent intent can be misleading: an argument may still hold a protocol object rather than display text. Match the surrounding calls and visibility changes as well as the argument source when choosing `before` or `after`.

## 3. Preserve call scope and prefer existing shared hooks

When upstream modifies a single call site, first look for an existing dispatcher or a feature-specific method that preserves the same timing, conditions and value flow. If neither works, consider `outerFingerprint.hookMethod(scopedHook(innerMember) { ... })`.
`scopedHook` restricts the inner callback through thread context while the outer method executes. Inside the inner callback, `it` refers to the inner invocation, while `outerParam` provides the outer invocation information.

The inner method is still hooked for every caller. Before hooking an inherited framework method or adding another callback to a common getter, check the [runtime hook costs](../../write-runtime-patches/SKILL.md#check-the-cost-of-a-hook).

The `scopedHook` block configures the hook at registration time. Put work triggered by the app inside `before` or `after`. Resolve an interface call to the concrete implementation the app invokes. The same method can run several times inside one scope. Check the key, resource ID or receiver that identifies the intended call. See [first-run initialization](../../../../app/src/main/java/io/github/nexalloy/morphe/shared/misc/initialization/initializationPatch.kt).

Continue reusing existing shared entry points for lifecycle events, Litho, image URLs, proto, and similar behavior.
On YouTube, register playback controller creation callbacks through `onCreateHook(callback)` or `onCreateHookMDX(callback)`. Use `addLithoFilter(filter)` for Litho and `addImageUrlHook`, `addImageUrlSuccessCallbackHook`, and `addImageUrlErrorCallbackHook` for image URLs.
Look for the corresponding registration entry point before adding new behavior.

## 4. Preserve fingerprint semantics, then separate the members to hook

Upstream APIs such as `Fingerprint`, `AccessFlags`, `Opcode`, `ResourceType`, `methodCall`, `fieldAccess`, and `resourceLiteral` have local compatibility implementations. Check new overloads and dynamic parameters using the workflow's [patcher API sync rules](../SKILL.md#sync-patcher-fingerprint-apis) before working around a missing API in an individual fingerprint.
Prefer preserving method signatures, string comparison modes, filter order, `MatchAfterImmediately` / `MatchAfterWithin`, and version conditions while replacing the corresponding imports. Adapt `custom` callback forms to the local API.

`match()` returns a unique match. Calling a fingerprint directly is shorthand for `match().method`. Keep the upstream filters, including their order and distances. DexKit handles built-in filters directly. Custom predicates fall back to the Kotlin matcher. Read `instructionMatches` or `stringMatches` for captured operands and indices.

Keep partial descriptors such as `"L"` in the original filters. DexKit derives indexed constraints from the instruction sequence. Do not duplicate those constraints in `custom` or assume a generated `opCodesMatcher` is available there.

`classFingerprint` uses all parent methods that satisfy the parent fingerprint, including its instruction filters. A child can be unique across multiple parent classes. Check the final chain before changing the parent. If the compatibility layer truly lacks a capability needed by this upstream change, extend the shared implementation and check other consumers.

Preserve upstream `anyInstruction` alternatives at the same instruction position, including mixtures of strings, opcodes, method calls, and other filters. Keep independent groups of alternatives in the same fingerprint so all valid combinations remain possible. Split a fingerprint only when differences such as enclosing method signatures or instruction sequences cannot be expressed together. In that case, check each branch's enclosing and called methods against upstream and validate the final finder on each branch, even when helpers use `@SkipTest`.

When the target is the fingerprint's matched method itself, use `SomeFingerprint.hookMethod`, `.method`, or `.constructor` directly. When upstream obtains a different target through `instructionMatches`, use the matched instructions' `methodRef`, `fieldRef`, and `classRef` locally, then expose independent finders through `findMethodDirect`, `findFieldDirect`, and `findClassDirect` as needed. Access those members through `::finder.method`, `.field`, `.clazz`, and related properties.

For calls to bundled libraries whose names or implementations change between APKs, locate the call relative to a matched instruction and constrain its invoke opcode, parameter types, and return type. Check both ordinary and range invoke forms when applicable, and require a unique result within that region. Verify the value reaches the same upstream injection point before choosing the runtime hook; a familiar library method name alone is insufficient.

When inspecting an APK with `dexsql`, a descriptor can appear in several DEX files as a definition or reference. If decoding is ambiguous, select the `file_id` containing the method body and pass `--file-id`; a reference alone does not show the implementation.

When a caller still reads references through `instructionMatches[n]`, recheck the meaning of each index after changing filters.
Matching a parent method may only serve to locate a child method that is the actual hook target.
For multiple targets, use `findMethodListDirect { }` + `Fingerprint.matchAll` + `::finder.dexMethodList` and install hooks individually. For a single target, check uniqueness.

Upstream Morphe's `Fingerprint.method` can select the first match. In NexAlloy, `SomeFingerprint()` and `match()` both check uniqueness through `matchOrNull()`, which returns `null` for zero matches and fails on ambiguity. For an intermediate fingerprint with multiple matches, verify that every candidate leads to the same final target before selecting a representative with `matchAll().last()`. Explain that equivalence in a comment. If the final targets differ, resolve the ambiguity using the upstream injection point.

## 5. Use the shared override interface for feature flags

On YouTube, upstream `insertLiteralOverride` for client Boolean flags usually maps to `youtube.insertLiteralOverride(flagId, valueOrCallback)`. The shared override entry point hooks flag query methods and passes the original value to the corresponding callback, so there is no need to port injection code separately for every query location.

Preserve the original version conditions and the extension's handling of the original value. First confirm that the constant belongs to this flag query mechanism.

Check for a consumer of the override in each app's patch list. YouTube installs `FeatureOverride`. YouTube Music uses its own hook for the bold icon flag.

## 6. Maintain runtime version branches and test annotations together

Version adaptation usually involves three parts: adding or updating version comparison results and their initialization; choosing the corresponding fingerprint in the patch body; and adding `@RequireAppVersion` / `@get:RequireAppVersion` to fingerprints or finder getters. Preserve supported older version paths and select match conditions and hook targets by version.

Distinguish explicit upstream version guards from comments describing signature variants. Preserve explicit guards. When upstream accepts multiple structural alternatives without a version guard, retain that acceptance through matching or a fallback finder. Check the available APKs before deriving a hard version boundary from a comment; a signature may already exist in earlier releases. Keep the upstream comments synchronized while basing runtime selection and test applicability on the supported behavior.

`@RequireAppVersion` is read by fingerprint tests and does not automatically guard runtime hooks. The current `UnitTestAnnotations.kt` treats both min and max boundaries as inclusive; check the implementation when specifying test ranges. `@SkipTest` is for helper fingerprints that are not used directly or intentionally match multiple targets and are covered by another finder. The final finder actually used should still be validated.
For YouTube only, if the last version targeted by a fingerprint is `x.y.z`, `@RequireAppVersion` can use `x.y+1.000` as `maxVersion` because YouTube does not release versions where `z` is zero.

## 7. Port settings keys and structure alongside behavior

Copy all Preference declarations in `*Patch.kt` from upstream, preserving entries, order, grouping, version conditions, and related comments. When a feature is not implemented, comment out its Preference declaration; if an entire group is unimplemented, the whole group may be commented out. Preserve complete declarations and their arguments for comparison and later restoration.

Preserve the upstream meaning of `PreferenceScreen.*.addPreferences` and preference keys, summaries, entries, and entryValues, using local `shared.misc.settings.preference` models. Replace string class names for upstream custom preferences with the corresponding `Class` references passed to `tag`.

When upstream moves or renames settings, check removal of old entries, duplicates, and local layout references. The build already generates strings and copies resources; inspect the input scope of those tasks before adding resource handling.

Follow each option from its parent screen and category through the extension to the hook that applies it. Check shared helpers that take a screen as an argument. Use `BasePreferenceScreen.PreferenceContainer` when callers can supply a screen or a category. Remove obsolete sort keys after a move to an explicitly ordered category.

Check the final properties after construction. [NonInteractivePreference](../../../../app/src/main/java/io/github/nexalloy/morphe/shared/misc/settings/preference/NonInteractivePreference.kt) sets `isSelectable` after creating the tagged class. Pass `selectable = true` for a tappable control such as `SeekBarPreference`. Leave static previews non-selectable. Check required strings, arrays, layouts and drawables in the packaged resources, including explicit title overrides and variant XML files.

Reflect setting structure changes in local screen/group construction interfaces and Preference models, including icons, layouts, ordering, dependencies, and new attributes. When multiple features append to the same settings group, reuse a shared registration entry point and insert the group only once. When a custom Preference depends on properties assigned at runtime, preserve the order: build it, assign properties, then attach it.

## 8. Adapt dependencies and registration to local execution

Local `dependsOn` executes dependency patches first and records their success. Preserve dependencies for initialization and shared hooks actually used. When local build tasks or global entry points handle work performed by upstream dependencies, verify the corresponding implementation before adjusting dependencies.

Keep synchronized patches reachable from the target app's patch list (`YouTubePatches`, `YTMusicPatches`, or `RedditPatches`), directly or through dependencies. An extracted dependency that preserves an existing feature does not need a new user-facing patch entry. Add new patches only when explicitly requested by the user. Build settings after all features have registered their settings. On YouTube, the shared flag hook applies registered overrides. Defining a patch variable alone does not execute it.

## 9. Translate added bytecode members to reflection and adapter interfaces

When upstream adds helper methods, interfaces, or field access bridges to host classes, first check whether local fingerprints can resolve the members, then perform the same work through reflection and existing proxy/interface adapters.

When reading fields, calling methods, or passing host objects through adapter interfaces, also check object types, field availability, and read/write timing.

For reflective static calls, pass `null` as the receiver before the explicit method arguments (`Method.invoke(null, ...)`).
Preserve upstream nullability, including enum lookups that may return null and are accepted by the extension.

## 10. Sync upstream comments and preserve implementation locations and progress markers

Sync comments in `*Patch.kt` and `Fingerprints.kt` with upstream. Preserve the original wording of applicable rationale, version notes, KDoc, feature descriptions, and `region` / `endregion` sections. Add a brief local explanation where the runtime hook needs a different approach.

Organize implementations using upstream feature descriptions or regions. For a gap, place a `TODO` at the missing step and identify the behavior and the mapping or hook still needed. Comment out the complete Preference for an unavailable option. Keep working options enabled when only a separate subfeature is missing. Revisit a TODO when upstream simplifies the implementation or a reusable local hook becomes available.

Once a feature is complete, restore its Preference and remove TODOs for the completed parts, keeping upstream descriptions and sections.

## 11. Sync feature additions, removals, replacements, and moves

When upstream removes a hook, flag override, or call chain, or replaces it with a new mechanism, identify and remove the corresponding obsolete local behavior. If the replacement is not implemented, comment out the corresponding Preference and mark a TODO under the original feature description or region. Do not keep modifications withdrawn upstream merely because the replacement is missing.

When upstream renames or extracts logic into shared directories, follow references to update local imports, dependencies, callback registration, screen definitions, and resource names, and remove unused fingerprints and registrations. Check whether an existing shared hook already covers the behavior to avoid duplicate hooks.

New upstream leaf directories may contain independent patches or dependencies extracted from existing patches. Follow each dependency to the existing patch that uses it. When the merged extension supplies the change, verify the corresponding local call and its inputs.

## Limits of these rules

Check which branches execute, including the effect of registration and disabled Preferences. Use the sync workflow's [verification scope](../SKILL.md#4-verify).
