# Development Guide

## Project Structure

The primary hook entry point is [MainHook.kt](app/src/main/java/io/github/nexalloy/MainHook.kt).

### Patch Organization and Conventions

Patches adhere to a specific structure:

```text
📦your.patches.app.category
 ├ Fingerprints.kt
 └ SomePatch.kt
```

-   **Project-specific patches:** [app/src/main/java/io/github/nexalloy/morphe](app/src/main/java/io/github/nexalloy/morphe)
-   **Upstream patches:** [Morphe patch sources](morphe-patches/patches/src/main/kotlin/app/morphe/patches)

The Morphe submodule provides upstream patch sources and shared extension code.
The [Piko submodule](piko) provides the current X extension, and [Piko Patches Library](piko-patches-library) provides the shared settings UI. NexAlloy compiles the upstream NewX Activity and registry from source, and adapts the entry and Activity launcher for Xposed. Port current X patches from [Piko NewX](piko/patches/src/main/kotlin/app/crimera/patches/newx) into [NexAlloy NewX](app/src/main/java/io/github/nexalloy/morphe/newx), following the upstream patch directories and filenames. Keep runtime matchers in each package's `Fingerprints.kt` for test discovery.

### Contoso Patch Example

#### Add Contoso to module scope

- `app/src/main/AndroidManifest.xml`: Query package for module settings
- `app/src/main/res/values/arrays.xml`: Xposed scope recommendation
- `README.md`

#### `Fingerprints.kt`
```kotlin
package io.github.nexalloy.morphe.contoso.misc.unlock.plus

import io.github.nexalloy.morphe.Fingerprint

internal object IsPlusUnlockedFingerprint : Fingerprint(
    returnType = "Z",
    strings = listOf("genius"),
)
```

#### `UnlockPlusPatch.kt`
```kotlin
package io.github.nexalloy.morphe.contoso.misc.unlock.plus

import de.robv.android.xposed.XC_MethodReplacement.returnConstant
import io.github.nexalloy.patch

val UnlockPlus = patch(name = "Unlock Plus") {
    IsPlusUnlockedFingerprint.hookMethod(returnConstant(true))
}
```

#### `ContosoHook.kt`
```kotlin
package io.github.nexalloy.morphe.contoso

import io.github.nexalloy.morphe.contoso.misc.unlock.plus.UnlockPlus

val ContosoPatches = arrayOf(UnlockPlus)
```

#### `AppPatchInfo.kt`
```kotlin
import io.github.nexalloy.morphe.contoso.ContosoPatches

val appPatchConfigurations = listOf(
    // ...
    AppPatchInfo("Contoso", "com.contoso.app", ContosoPatches)
)

```

### Porting a Morphe Patch

Start with the [patch porting rules](.agents/skills/merge-upstream-patches/references/patch-porting.md).
For a release sync, use the diff to identify affected ports, then compare each
complete patch with the target revision. For a [full audit](.agents/skills/merge-upstream-patches/SKILL.md#audit-existing-ports),
also check unchanged files, disabled dependencies and partial implementations.

Trace a feature through three places.

1. **Registration.** Follow [AppPatchInfo.kt](app/src/main/java/io/github/nexalloy/AppPatchInfo.kt)
   to the app's patch array and its `dependsOn` calls. Check where the app consumes
   registered callbacks and flag overrides. [YouTube](app/src/main/java/io/github/nexalloy/morphe/youtube/YoutubeHook.kt)
   and [Music](app/src/main/java/io/github/nexalloy/morphe/music/MusicHook.kt) share
   code but install different hooks.
2. **Execution.** Map each upstream injection to the value it reads or changes.
   Preserve the order the patched app executes, including when the patcher
   repeatedly inserts instructions at index zero. Check the concrete method,
   receiver and version branch on each relevant APK.
3. **Settings.** Follow the option from screen and category to its extension
   callback. Keep upstream order, version guards, comments and resources.
   Check the final properties after the local preference builder runs.
   For example, `NonInteractivePreference` needs `selectable = true` for a
   tappable custom control.

Prefer an existing runtime hook or a small, verifiable adaptation. If a feature
would require maintaining fragile mappings across releases, document the
missing step with a `TODO` in its upstream position and comment out the complete
unsupported Preference. Keep working parts available.

#### Scoped callbacks

The [hook DSL](app/src/main/java/io/github/nexalloy/Helper.kt) runs the outer
configuration block when the patch installs. Put app-triggered work inside
`before` or `after`. A scoped callback runs only while the outer method is
active on the same thread. In [first-run initialization](app/src/main/java/io/github/nexalloy/morphe/shared/misc/initialization/initializationPatch.kt),
`putLong` is the concrete editor method and the key identifies the relevant write.

```kotlin
GlobalConfigGroupFingerprint.hookMethod(scopedHook(putLong) {
    before {
        if (it.args[0] == COLD_STORED_TIMESTAMP) InitializationPatch.onGlobalConfigUpdated()
    }
})
```

Here `it` describes the inner call and `outerParam` describes the enclosing
call. In an `after` callback, check `hasThrowable()` before transforming the result.

### Porting Upstream Fingerprints

Declare reusable fingerprints as named `object`s extending `Fingerprint`. Use the
constructor arguments for the method signature, class constraints, strings, and
instruction filters. Inside a patch, `SomeFingerprint.hookMethod(...)` resolves and
hooks the method. In a DexKit context, `SomeFingerprint()` is shorthand for
`SomeFingerprint.match().method`. Both require a unique match.
See [FingerprintCompat.kt](app/src/main/java/io/github/nexalloy/morphe/FingerprintCompat.kt).

- Use DEX descriptors such as `"Z"` and `"Landroid/view/View;"` for types.
  `parameters = emptyList()` matches a method with no parameters. A descriptor
  fragment ending in `;`, such as `"/MusicActivity;"`, matches a type suffix.
- Use `definingClass` for a known class or descriptor fragment, and
  `classFingerprint` to search the classes found by another fingerprint.
- Declare method modifiers with `accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)`.
  The constructor matches the exact set of flags.
- `strings = listOf("text")` matches full literals in any order. Use
  `strings = listOf(string("text", StringComparisonType.CONTAINS))` when
  porting a substring match.
- Use `custom = { ... }` for additional DexKit `MethodMatcher` criteria. If
  resolution needs multiple queries or further Kotlin filtering, expose the
  result with a direct finder such as `findMethodDirect` or `findClassDirect`.

#### Resource literals

Use `resourceLiteral` to resolve resource IDs when the fingerprint runs.
`MainHook` initializes the resource mapping before applying patches.

```kotlin
internal object ToolbarFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(resourceLiteral(ResourceType.ID, "toolbar")),
)
```

#### Instruction filters and method resolution

Use `methodCall`, `fieldAccess`, and `opcode` to describe instructions. The
filters match in declaration order and can specify locations such as
`MatchAfterImmediately()` relative to the previous match.

Use `anyInstruction(...)` for alternatives at a single instruction position.
It accepts different filter types in the same group.

```kotlin
internal object MotionEventFingerprint : Fingerprint(
    definingClass = "/MusicActivity;",
    filters = listOf(
        methodCall(smali = "Landroid/view/MotionEvent;->getY()F"),
        methodCall(
            smali = "Landroid/view/View;->setTranslationY(F)V",
            location = MatchAfterWithin(8),
        ),
    ),
)
```

Call `MotionEventFingerprint()` to resolve the method. Instruction filters apply
even to a single candidate. DexKit evaluates supported sequences directly.
Sequences with unsupported predicates use the Kotlin matcher. Read
`MotionEventFingerprint.instructionMatches` for captured operands and indices.
Use `matchOrNull()` for an optional method and `matchAll()` when several are
expected.

When the hook targets a method or field referenced by an instruction, expose
that member through `findMethodDirect` or `findFieldDirect` in `Fingerprints.kt`.
Resolve it in the patch with `::finder.method` or `::finder.field`.
Keep the runtime version check and the test range aligned. Use
`@RequireAppVersion` on objects and `@get:RequireAppVersion` on finder properties.
These annotations control test selection. The patch still needs to choose the
appropriate branch at runtime.

### Extension Modules

Shared extension code lives in [morphe-patches/extensions](morphe-patches/extensions) and is organized into modules by app.

## Unit Testing

Place original APKs in `app/binaries/` and prefix their filenames with the
package name. The fingerprint test runner covers all supported apps listed in
`FingerprintTestReport.testApps` (see
[FingerprintTestReport.kt](app/src/test/java/io/github/nexalloy/FingerprintTestReport.kt)
and [FingerprintsKtTest.kt](app/src/test/java/io/github/nexalloy/FingerprintsKtTest.kt)).

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest
```

Use the [APK coverage rules](.agents/skills/test-fingerprints/SKILL.md) and
check `app/build/reports/fingerprints/testDebugUnitTest.json` for the expected
APKs, packages and final member descriptors. Investigate empty groups, unexpected
skips and changed targets. The runner discovers packages via `Fingerprints.kt`
and includes shared packages for YouTube and Music.

Verify the affected feature separately. For a setting, check that the entry
appears in the right category, responds to input and changes behavior when
enabled or disabled. Report which of the build, fingerprint and device checks
you performed.

## Staying in Sync

[sync-fork](.agents/skills/sync-fork/SKILL.md) merges upstream NexAlloy, fetches the latest APK of every supported app, fixes the fingerprints that broke, and opens a pull request. A scheduled T3 Code task on the devbox runs it daily. Review and merge the pull request yourself, because merging to `main` publishes a build.

## Builds and Releases

[.github/workflows/android.yml](.github/workflows/android.yml) runs on every push to `main`:

-   It builds the APK and publishes it as the `autobuild` prerelease (the dev build). The in-app nightly update check reads that release and expects exactly one `NexAlloy-<commit>.apk` on it.
-   Every fourth change since the last stable release (`RELEASE_EVERY`, counted on `main`'s first-parent history, so a merged branch is one change) it also publishes the same APK as a stable release tagged `2.0.N`. The first run publishes one right away. To release sooner, run the workflow by hand on `main` with "Publish a stable release now"; a manual run on any other branch is skipped.
-   `N` is the version code. The workflow sets it to the larger of `versionCode` in `app/build.gradle.kts` and the last release's code plus one, so dev builds always install over the last release.

The workflow signs with four repository secrets and fails early without them: `KEYSTORE` (the keystore file, base64), `KEYSTORE_PASSWORD`, `KEYSTORE_ALIAS` and `KEYSTORE_ALIAS_PASSWORD`. Local release builds read the same values from an untracked `signing.properties` in the repository root.
