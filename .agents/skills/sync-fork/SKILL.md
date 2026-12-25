---
name: sync-fork
description: Bring this fork up to date in one pass. Merge upstream NexAlloy, fetch the latest APK of every supported app, fix the fingerprints that broke, and open a pull request. Use for the scheduled sync and when asked to "update everything".
---

# Sync the fork

This fork is `neyako/SexAlloy` (`origin`). It tracks `NexAlloy/NexAlloy` (`upstream`) and adds its own apps (Meta, TikTok, Zalo, Gmail, Discover, SoundCloud, Proton VPN, AllTrails, extra X patches). A sync merges upstream's `main` and keeps every supported app working on its newest Play Store version.

Durable state lives outside the repository under `~/.local/share/sexalloy/`:

| Path | Contents |
| --- | --- |
| `apks/<package>/` | Every downloaded original APK, named `<package>-<versionName>-<versionCode>.apk` |
| `sync/` | The scheduled run's own Git worktree |
| `tools/baksmali.jar` | baksmali 2.5.2 for reading bytecode |

## 1. Workspace

Interactive sessions work in their current worktree. The scheduled run uses `~/.local/share/sexalloy/sync`. Create it once from the main checkout with `git worktree add ~/.local/share/sexalloy/sync origin/main --detach`, and copy `local.properties` (`sdk.dir=/home/neyako/Android/Sdk`) into it.

```sh
git fetch origin && git fetch upstream
git submodule update --init
```

In a new worktree that you will throw away, add `--depth 1` to the submodule command: it fetches about 30 MB instead of 630 MB. Keep full history in `sync/`, where pins get bumped and compared.

If an open pull request from a `sync/` branch exists (`gh pr list --repo neyako/SexAlloy --state open --search "head:sync/"`), check out that branch and update the same pull request. Otherwise start `sync/<YYYY-MM-DD>` from `origin/main`. Never commit to `main` directly: every push to `main` publishes a build to users.

## 2. Decide whether there is work

```sh
git rev-list --count HEAD..upstream/main
python3 .agents/skills/download-apks/scripts/fetch_latest.py
```

`fetch_latest.py` downloads the newest APK of every app in `FingerprintTestReport.testApps` into the store. It merges TikTok's `df_a_dex` split into the base APK, prints `new <file>` for new versions, and symlinks the two newest versions of each app into `app/binaries/`. A download failure is reported but does not stop the other apps, unless the host itself is down (Cloudflare 52x, DNS or connection failure): then it checks the remaining apps on APKPure instead, and downloads a newer build only if its signing certificate matches the stored APK. Apps APKPure does not list, or lists only as an older, beta, TV or Wear build, are reported as failed: check those on APKMirror. If a Cloudflare challenge blocks the endpoint, do not try to bypass it.

Stop here and report "nothing to sync" when upstream has no new commits and no app has a new version.

## 3. Merge upstream

```sh
git merge --no-ff upstream/main -m "Merge upstream NexAlloy (<short sha>)"
git submodule update --init
```

Take upstream's submodule pins as they are. The [merge-upstream-patches](../merge-upstream-patches/SKILL.md) skill is upstream's Morphe release process and does not apply here.

Resolve conflicts so both sides keep working:

- `README.md`: keep this fork's text and layout. Add new upstream features to the matching app's list in the fork's style, and drop upstream's version labels.
- `AppPatchInfo.kt`: keep the fork's app entries and plain names (for example `X`, not `X (12.48.1-prod.01)`). Add new upstream patch arrays to the existing entries.
- Patch code: when upstream adds a filter or option next to a fork change, implement both in the fork's structure. Do not drop either side.

## 4. Build and test

Run one Gradle build at a time on the devbox, and never fan the fixes out to parallel agents. Each fingerprint run loads large APKs into DexKit, and four parallel runs used up the 31 GB of RAM and 32 GB of swap and stalled the machine.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest --tests io.github.nexalloy.FingerprintsKtTest
python3 .agents/skills/merge-upstream-patches/scripts/summarize_fingerprints.py --details
```

Read [test-fingerprints](../test-fingerprints/SKILL.md) for the report and the rule on isolated failures. The test task can fail while the report is still complete: judge the report, not the Gradle exit code. A failure that only shows up on the older linked version of an app is not worth fixing. Fix every fingerprint that fails on the newest version of an app.

## 5. Fix broken fingerprints

For each failure, open the fingerprint and its patch, then read the newest APK's bytecode around the old target:

```sh
D=.agents/skills/sync-fork/scripts/disassemble.py
python3 $D <old apk> <new apk> --class 'Lcom/x/dms/repository/h9;'
python3 $D <old apk> <new apk> --contains profile_primary_action_buttons_enabled
```

It reads every dex file but disassembles only the ones that mention the class or text, writes them to `captures/smali/<apk>/<dex>/`, and prints the matching smali files. Pass text without the surrounding quotes. Later searches reuse what is already there. Avoid `--all`: a full dump of one large app is over 1 GB and takes about a minute. Calling `baksmali.jar d <apk>` directly only covers `classes.dex`.

- YouTube, YouTube Music, and Reddit come from Morphe. Check `morphe-patches/patches/src/main/kotlin/app/morphe/patches` for a newer fingerprint first, since upstream may already have fixed it.
- X comes from Piko (`piko/patches/src/main/kotlin/app/crimera/patches`). Check Piko first, then the bytecode.
- Every other app is this fork's own code, and Proton VPN and AllTrails have no reachable upstream (`hoo-dles/morphe-patches` is blocked on GitHub). Derive those fixes from the bytecode.
- Change the matcher so it finds the same method in both linked versions when you can. Add a version branch only when the code really diverged. Follow [DEVELOPMENT.md](../../../DEVELOPMENT.md) and [write-runtime-patches](../write-runtime-patches/SKILL.md).
- Rerun the test on that app alone (prefix the other folders in `app/binaries/` with `.` and restore them afterwards) until the newest version passes.
- Fix only what broke. Do not add features or refactor neighbors. If you cannot place a fix confidently, leave the fingerprint as it is and list it in the pull request.

Commit each app's fixes separately, for example "Fix Instagram 460 fingerprints".

## 6. Publish

```sh
git push -u origin HEAD
gh pr create --repo neyako/SexAlloy --base main --title "Sync upstream and <apps> fingerprints" --body ...
```

Always pass `--repo neyako/SexAlloy` to `gh`. With the `upstream` remote present, `gh` can otherwise open the pull request on NexAlloy/NexAlloy.

The pull request body lists the upstream commits merged, the new app versions tested, the fingerprints fixed, and the failures left open with the reason for each. Do not merge it: merging to `main` publishes a build to users, so the owner reviews and merges.

Finish with a short report that has the PR link and the same four lists.
