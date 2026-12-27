---
name: measure-youtube-jank
description: Measure YouTube UI jank on Android with NexAlloy disabled, a baseline build and a candidate build. Use for list scrolling and switching between the portrait video page and miniplayer.
---

# Measure YouTube jank

Use [scripts/measure.py](scripts/measure.py) from the repository root with Python 3 and adb.
By default the script force-stops YouTube, opens search results or plays a video, injects gestures,
and writes frame data to a new JSON file. It leaves the last screen open. It does
not install apps, change LSPosed settings or configure the display.

## Set up a fair comparison

1. Select the requested device with `adb devices -l`. Always supply the serial.
   Keep the screen awake, unlocked and in portrait. Keep the YouTube build,
   refresh rate, display size, density and patch settings constant. Record the
   refresh rate, LSPosed build and patch selections alongside the JSON results.
   After a framework update, repeat the baselines under the new build and
   keep the earlier measurements separate.
2. Compare the **whole module disabled**, the previous release build enabled
   and the candidate release build enabled. Keep copies of both APKs before
   rebuilding. Check installed hashes, since local builds can have identical
   version and commit strings. Let compilation, app initialization and thermal
   throttling settle. Keep profilers and per-call logging out of measured runs.
3. Use `adb -s "$serial" shell lspctl module --help` to check local syntax.
   When supported, use `lspctl module disable` or `enable` for
   `io.github.chsbuffer.revancedxposed` and check `module show` for the same
   user. If unavailable or rejected, open LSPosed Manager from its notification,
   select NexAlloy and verify the master switch. Preserve app scope and patch
   selections. Disabling one patch is a separate diagnostic condition.
4. Confirm the switch in the manager or CLI and the process state in the run.
   `--expect` checks fresh YouTube PID logs for the module version and patch
   failures. If framework logs are private, the script accepts the module's
   DexKit library load and current patch cache ID together. Check the APK
   hash separately. Missing logs alone cannot prove a module is disabled.

## Collect

Set `serial` to the target and `out` to a fresh ignored directory. Change
conditions explicitly between runs. For example, with the module disabled,

```sh
tool=.agents/skills/measure-youtube-jank/scripts/measure.py
mkdir -p build
out=$(mktemp -d "$PWD/build/youtube-jank.XXXXXXXX")
python3 "$tool" run --serial "$serial" --expect off --output "$out/off-1.json"
```

Use `--expect on` and unique output names for enabled builds. For short runs,
use the same `--pairs` and `--trips` for every build. Repeat in reverse order,
for example off, previous, candidate, candidate, previous, off.
Run `--scenario list` and `--scenario player` separately if one workload is
unreliable. The default runs both. Check the selected UI and content before
adapting coordinates or changing the target.

- **List** opens the same `android` search, waits for the results recycler and
  warms each gesture. Each run has six pairs of 600 ms drags and six pairs of
  240 ms flings. The first visible child's identity or position must change
  after each swipe. Avoid horizontal carousels and check for ads or overlays
  when a run looks unusual. Even the same query can alternate between channel
  cards and a Shorts grid. Record the visible layout. For a separate comparison
  with more uniform results, try `--query "MIT 18.06 Linear Algebra Spring 2005 Gilbert Strang"`
  in every condition. Keep different queries separate.
- **Player** opens the same MIT lecture in portrait, warms one round trip and
  measures ten more. Drag down for 410 ms to collapse, then **tap the measured
  center** of the miniplayer to expand. Swiping up can move it. Check the
  `watch_player` bounds and the playing media session after every transition.
  When replacing the video, supply both `--video ID` and `--title SUBSTRING`.
- Each workload normally starts a new process. For a deferred hook, also test
  first use and the return to the original screen. For example, open Shorts,
  return to the feed, then use `--reuse --scenario list` without switching
  builds. This requires the same PID and its startup logs. Keep that result
  separate from fresh launches.

If a gesture misses, playback stalls or the app restarts, resolve the
interruption and repeat the affected run. Keep valid slow frames. Stop
playback after testing and restore the intended module state, display and
audio settings.

## Interpret

```sh
python3 "$tool" summary "$out/off-1.json" "$out/off-2.json"
```

Report each gesture separately. Pool the Android process counts across runs
and show the per-run variation. Separate UI jank from video decoder drops.
Compare the candidate with both the previous build and the disabled baseline.

- The script resets `gfxinfo` per gesture and reads the process summary once.
  It deduplicates valid `framestats` rows by intended vsync. Frame history can
  be shorter than the summary on high-refresh displays.
- `intervals` counts nominal rates in rounded Hz. Check each gesture's actual
  frame budget before comparing runs. Sample the active display mode if the
  interval is unavailable. Keep adaptive and fixed rates separate.
- Times are median/p95 milliseconds including scheduling delays. `main` spans
  input start to sync queued, `inputs` spans input start to animation start for
  nonzero InputEventId, and `layout` spans traversals start to draw start.

## Attribute a slow transition

Use a separate diagnostic pass for each group to investigate
[runtime hooks](../write-runtime-patches/SKILL.md#check-the-cost-of-a-hook).
Verify playback and player bounds as in the timed runs. For expansion, start
counters at the tap and stop after the animation. Exclude the preceding
collapse.

Save raw `framestats` per gesture. Capture the main thread and RenderThread
in Perfetto with scheduling, graphics, view and input events. Check for trace
loss, confirm the process and match the app's `ACTION_DOWN` to each gesture.
Align timestamps in the same clock domain. If you select the heaviest frame in
a time window, use one frame per gesture, publish the selection rule and check
that nearby window boundaries give a similar result.

- Split each complete frame at `IntendedVsync`, `HandleInputStart`,
  `AnimationStart`, `PerformTraversalsStart`, `DrawStart`, `SyncQueued` and
  `FrameCompleted`. Check that the intervals sum to the frame duration.
  The interval before input can include previous work. The interval after
  enqueueing includes synchronization and waiting. Actual presentation
  requires a valid presentation timestamp.
- Intersect those intervals with thread states to separate CPU execution,
  runnable delays, sleep and blocking. Charge nested slices once, including
  measurements inside layout. Keep any unexplained remainder visible.
- Compare CPU time over the same elapsed window per gesture too. This includes
  input dispatch and tasks outside frames and accounts for different numbers
  of rendered frames. Avoid summing overlapping frame durations as tap latency.
- Compare completion against each frame's own `FrameDeadline` when available.
  Report those counts separately from the Android process jank summary.
