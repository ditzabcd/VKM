# VKM — Void Kernel Manager

Lightweight root kernel manager for Android, built by Ditz.
AMOLED Material 3 UI, validated sysfs writes with read-back verification and
rollback, no daemons and no background polling.

Target device: Infinix HOT 60 Pro+ (X6886, MediaTek MT6789), Android 15/16.
Works on any rooted device that exposes the nodes below.

## Status

| Area | State |
| --- | --- |
| Build | GitHub Actions `Android CI` — green on `main` |
| Verified run | `50519800447`, commit `1323c2a`: compile, unit tests, lint, release, APK packaging all passed |
| Tests | 32 unit tests, 0 failures (NodeSpec 9, ApplyEngine 8, Profile 6, CpuCluster 5, SuShell 4) |
| APK | `VKM-debug.apk` 5.789.811 B SHA-256 `bf8d5227db1418e085231f57dd14fa614a1f0d78bf6bf2270e34dd7e73cd265f`; `VKM-release-unsigned.apk` 4.700.020 B SHA-256 `69c4c33b973031f1e3f25169d82163d65f2ce342707d1aa43ca42ee35079ee1d` (run 50519800447) |
| Device test | pending install on X6886 |
| Root providers | KernelSU Next, KernelSU, Magisk, APatch (probed, not assumed) |

## Features

- Dashboard: device, kernel, Android, security patch, root provider, uptime,
  CPU usage/temperature, battery level/status/temperature/voltage/current, RAM,
  swap, zram, GPU.
- CPU: per-cluster governor, min/max frequency from driver lists, current
  frequency, per-core load, online cores.
- GPU: devfreq / MediaTek gpufreq / `/sys/kernel/gpu` probing, frequency, load,
  governor and limits when writable nodes exist.
- Memory: `/proc/meminfo`, swap, zram, swappiness, `vfs_cache_pressure`, dirty
  ratios (range checked).
- Storage and I/O: block queue scheduler and read-ahead per device.
- Thermal and battery: thermal zone list, SoC temperature, battery details.
- Profiles: Default / Performance / Balanced / Battery built from device values,
  plus save, apply, update, delete, export, import.
- Tools: kernel info, root checker, read-only sysfs browser, property viewer,
  command history, configuration backup/restore, diagnostics.

Every write goes through one pipeline: existence check → rule validation →
current value read → previous value backup → write → read-back verify →
rollback of the whole batch on any failure.

## Safety rules

- Only `/sys/**` and `/proc/sys/**` paths can be written.
- Values are restricted to `[A-Za-z0-9_.:+-]`, 64 chars max, no surrounding
  whitespace, and must be inside the driver reported list/range.
- Frequencies and governors are offered only from `scaling_available_*`.
- No LMKD / Android memory-management changes, no thermal overrides, no
  partition or block-device writes, no free root shell, no kernel flashing.
- Monitoring stops in `onStop`; there is no service, worker, receiver or boot
  hook.
- Root shell is spawned per command with an 8 s timeout and never kept open.

## Project structure

```
app/src/main/java/com/ditz/vkm/
  root/      RootShell, SuShell, RootManager, RootProvider, RootResult
  sysfs/     NodeSpec, NodeAccess, FileNodeAccess, RootNodeAccess
  engine/    ApplyEngine (validate/verify/rollback), BaselineStore
  device/    DeviceInfo, DeviceRepository, CpuCluster, CpuLoad, GpuManager,
             MemoryManager, IoManager, ThermalManager, BatteryReader
  profiles/  Profile, ProfileFactory, ProfileRepository
  monitor/   Ticker (lifecycle bound)
  ui/        MainActivity, fragments (Home/CPU/GPU/Memory/Tools),
             SettingsActivity, ProfilesActivity, SysfsBrowserActivity, Ui builder
  util/      Fmt, ProcFiles, Prefs, Tasks
app/src/test/java/com/ditz/vkm/  unit tests (no device, no root)
docs/      fkm-analysis.md, feature-mapping.md, architecture.md,
           device-compatibility.md, report.md
```

## Build

Builds run in CI; no local SDK required.

```sh
gh workflow run "Android CI" --repo ditzabcd/VKM --ref main
gh run watch
gh run download <run-id> -n VKM-apk
```

Workflow `.github/workflows/android-ci.yml`:

1. checkout, JDK 17 (Temurin), SDK 36 + build-tools 36 via `sdkmanager`
2. Gradle 8.11.1 with dependency cache
3. project layout validation
4. `assembleDebug`, `testDebugUnitTest`, `lintDebug`, `assembleRelease`
5. APK sanity (`unzip -t`, `aapt2 dump badging`, `apksigner verify`)
6. artifacts `VKM-debug.apk`, `VKM-release-unsigned.apk`, `CI-REPORT.md`

Local build (optional, same commands):

```sh
ANDROID_HOME=/path/to/sdk gradle assembleDebug
```

Signing is not configured in the repository. Release output is unsigned by
design; use your own keystore locally or GitHub Secrets.

## Install (device)

```sh
adb install -r VKM-debug.apk
```

Grant root when the root manager prompts. VKM shows an explanation dialog while
root is missing; every control re-checks the node before writing.

## Limits

- GPU write controls appear only when the kernel exposes writable devfreq
  nodes; stock MT6789 exposes read-only frequency info.
- Thermal zone names vary by vendor; the SoC temperature uses the first
  CPU/SoC-looking zone and shows `—` when none matches.
- Colour control, sound, vibration, LED, wakelock blocking, kernel flashing and
  per-app profiles are intentionally out of scope.
