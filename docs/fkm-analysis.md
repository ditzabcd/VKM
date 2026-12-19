# FKM static analysis — reference only

Reference file: `FKM.apk` (kept in the project root, unmodified).
Toolchain: `jadx 1.5.6` (sources + resources decode), `unzip`, manual review.

> Scope note: this analysis only documents structure and behaviour of the
> reference app. No protection is bypassed, no credential is extracted, no code
> is copied into VKM. All VKM implementation is written from scratch.

## 1. Identity

| Item | Value |
| --- | --- |
| Package | `com.franco.kernel` |
| Version | 7.0.48 (versionCode 1906262015) |
| minSdk / targetSdk | 26 / 36 (compileSdk 36) |
| APK size | ~7.8 MB |
| Native libs | `libintegrity.so` (arm64), `libdatastore_shared_counter.so` |
| Protection | Google Play PairIP (`com.pairip.*`, integrity initializer) |
| Root library | `com.topjohnwu.superuser` (libsu, no persistent shell service in manifest) |
| UI stack | AppCompat, Material, ViewPager2, Preference, ConstraintLayout, Room, WorkManager, okhttp3, kotlinx.serialization |

The app is heavily R8/obfuscated. Named classes survive mainly in
`com.franco.kernel.activities`, `fragments`, `utils.health`, `services`,
`workers`. Those names are what the analysis leans on.

## 2. Manifest surface

- Permissions: `RECEIVE_BOOT_COMPLETED`, `INTERNET`, `ACCESS_NETWORK_STATE`,
  `ACCESS_WIFI_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`,
  `FOREGROUND_SERVICE_SPECIAL_USE`, `BATTERY_STATS`, `DUMP`,
  `PACKAGE_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`,
  `READ/WRITE_SYNC_SETTINGS`, `ACCESS_COARSE_LOCATION`.
- 28 activities: `MainActivity`, `SettingsActivity`, `GovernorProfiles`,
  `VoltagesActivity`, `SocTunablesActivity`, `CoreControlActivity`,
  `SystemMonitorActivity`, `BatteryMonitorActivity`, `WakelockBlockers`,
  `LowMemoryKiller`, `StuneBoost`, `PpmActivity`, `GedActivity`,
  `KlapseActivity`, `Klapse2Activity`, color control (`DisplayProfiles`,
  `NightShift`, `HighBrightnessMode`), per-app profiles, scripts, custom
  tunables, JSON docs/schema, `OpenJsonUrl`, `FakeQuickTileActivity`.
- Services: `ForegroundAppDetectionService`, `CpuTempService`,
  `AmbientLightSensorService`, night shift, `NewBatteryMonitorService`,
  `FlashNotifService`, `PerfMon`, 8 quick-tile services, WorkManager internals.
- Receivers: boot completed, package replaced, night shift / HBM toggles,
  reboot, battery widget.
- Providers: `PrefsProvider` (authority `com.franco.kernel.prefs_provider`,
  used by widgets/quick tiles), `FileProvider`, `androidx.startup`.
- Assets: `interactive_angler`, `interactive_bullhead`, `interactive_op3`,
  `interactive_mido`, `profiles_<device>` — per-device governor/tunable
  presets, mostly for older Nexus/OnePlus hardware, loaded from assets.
- No exported service holds a root shell; root work happens through libsu
  `Shell.getShell()` inside app processes and workers.

## 3. Navigation and screens

Bottom drawer/viewpager style main screen with fragments: `Dashboard`,
`CpuManager`, `KernelSettings` (tabs `CUSTOM`, `IO`, `LED`, `MEMORY`, `MISC`,
`SCHEDULER`, `SOUND`, `VIBRATION`), `SystemMonitor` (CPU, GPU, RAM, I/O,
thermal zones, top processes, dmesg, wakelocks, zram, DDR bus, CPU freq stats),
plus `BatteryMonitor`, `PerAppProfiles`, `ScriptsManager`, `Flasher`,
`BackupRestore`, `BuildPropEditor`, `Settings`.

## 4. Kernel read/write patterns observed

Collected from string literals and the `utils.health` classes:

- **CPU**: `/sys/devices/system/cpu/cpuN/cpufreq/{scaling_cur_freq,
  scaling_min_freq, scaling_max_freq, scaling_governor,
  scaling_available_frequencies, scaling_available_governors, cpuinfo_min_freq,
  scaling_driver}`, `/sys/devices/system/cpu/{online,offline}`,
  `/sys/devices/system/cpu/cpufreq/<governor>/input_boost_freq`.
- **EAS / HMP**: `/proc/sys/kernel/sched_util_clamp_min`,
  `sched_util_clamp_max`, `sched_util_clamp_min_rt_default`, `sched_boost`,
  `/proc/sys/kernel/sched_*`.
- **MediaTek**: `/proc/ppm/*` (enabled, mode, policy, userlimit/hard_userlimit
  freq and core, perfserv_*), `/proc/hps/*`, `/proc/gpufreqv2/gpufreq_status`,
  `/proc/gpufreqv2/fix_target_opp_index`, `/proc/gpufreq/gpufreq_opp_dump`,
  `/sys/module/ged/parameters/gpu_loading`, `/sys/class/thermal/thermal_message/sconfig`.
- **GPU**: devfreq based detection for Mali/PVR/Adreno/Kirin
  (`/sys/class/devfreq/*/`, `/sys/class/kgsl/kgsl-3d0/*`,
  `/sys/kernel/gpu/*`, `/proc/mali/*`).
- **Memory**: `/proc/meminfo`, `/proc/swaps`, `/sys/block/zram0/{disksize,
  comp_algorithm, initstate}`, `/proc/sys/vm/{swappiness, vfs_cache_pressure,
  dirty_ratio, dirty_background_ratio, dirty_writeback_centisecs,
  dirty_expire_centisecs, extra_free_kbytes, min_free_kbytes, overcommit_ratio,
  laptop_mode}`, `/sys/module/lowmemorykiller/parameters/minfree`.
- **I/O**: `/sys/block/%s/queue/{scheduler, read_ahead_kb, ...}`.
- **Thermal**: `/sys/devices/virtual/thermal/thermal_zoneN/temp`,
  `/sys/class/thermal/thermal_zoneN/temp`, MSM `msm_thermal` parameters.
- **Display/KLapse/LED/vibration/sound**: `kcal`, `klapse`, `mdss_fb`,
  `sound_control`, `timed_output/vibrator`, `leds/*` — not relevant to X6886.

Reads are plain file reads; writes are shell writes with values taken from
driver-reported lists. There is a JSON schema/doc generator and a "custom
tunables file manager", i.e. user-defined node paths, which VKM deliberately
does **not** copy.

## 5. Behaviour worth reusing (conceptually)

1. Group CPU work per cpufreq policy, not per core — matches big.LITTLE and
   MTK cluster layouts.
2. Probe several GPU back-ends in order; report unsupported when nothing
   matches.
3. Keep monitoring screens lifecycle bound; no always-on polling.
4. Store user profiles as JSON and let per-app/per-profile features reuse the
   same node map.
5. Show only controls whose nodes exist; never synthesize a path.

## 6. What VKM intentionally does differently

| Area | FKM | VKM |
| --- | --- | --- |
| Root | libsu shell, long lived | one-shot `su -c`, per command, strict timeout |
| Free-form tunables | custom node paths, scripts manager | fixed, discovered node set only |
| UI | single 5-tab shell | 5 tabs (Home/CPU/GPU/Memory/Tools) with a single settings screen |
| Verify/rollback | implicit | explicit read-back verification + batch rollback |
| Background work | services, workers, boot receiver, widgets | none: no daemon, receiver, worker or boot hook |
| Extra features | kernel flashing, build.prop editor, scripts | out of scope by design |
| Integrity/licensing | PairIP | none |

## 7. Device compatibility caveat

Most FKM tunables target Qualcomm/Google kernels (`kcal`, `klapse`, `msm_thermal`,
`kgsl`, `qpnp*`). On the X6886 (MediaTek MT6789) only the generic pieces apply:
cpufreq policies, `/proc/sys/vm/*`, zram, `/sys/block` queues, thermal zones,
MediaTek `gpufreq`/`ged` nodes when present. VKM therefore treats every node as
optional and renders an explicit unsupported state instead of a dead control.
