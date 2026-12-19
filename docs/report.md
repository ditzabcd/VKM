# VKM final report

Date: 2026-12-20. Repository: `ditzabcd/VKM` (private). Build: GitHub Actions only.

## 1. What was delivered

VKM is an independent Android kernel manager written from scratch after a static
analysis of the reference FKM APK. Nothing from FKM was reused: no code, no
resources, no obfuscated logic, no library, and the APK was never modified or
executed.

Layers:

| Layer | Classes | Responsibility |
| --- | --- | --- |
| Root gateway | `RootShell`, `SuShell`, `RootManager`, `RootProvider`, `RootResult` | one-shot `su -c` per command, stdout/stderr/exit code, timeout, cancel, provider detection |
| Node access | `NodeAccess`, `FileNodeAccess`, `RootNodeAccess`, `NodeSpec` | unprivileged reads, root reads/writes, path and value validation |
| Engine | `ApplyEngine`, `BaselineStore` | validate → exist → read → backup → write → verify → rollback batch |
| Device | `DeviceInfo`, `CpuCluster`, `CpuLoad`, `GpuManager`, `MemoryManager`, `IoManager`, `ThermalManager`, `BatteryReader`, `DeviceRepository` | discovery once, refresh while visible |
| Profiles | `Profile`, `ProfileFactory`, `ProfileRepository` | JSON profiles, device-derived presets, import validation |
| UI | `MainActivity`, 5 fragments, `SettingsActivity`, `ProfilesActivity`, `SysfsBrowserActivity`, `Ui`, `BaseFragment` | AMOLED Material 3, programmatic views, lifecycle bound ticker |
| Util | `Fmt`, `ProcFiles`, `Prefs`, `Tasks` | formatting, `/proc` reads, prefs, single IO executor |

## 2. Requirements traceability

| Requirement | Where |
| --- | --- |
| Root provider detection, no persistent shell | `RootManager`, `SuShell` (spawns and destroys per command) |
| stdout/stderr/exit code/timeout/cancel | `RootResult`, `SuShell.exec` |
| Path/value whitelist, no injection | `NodeSpec.isSafePath`, `NodeSpec.isSafeValue`, `SAFE_VALUE` regex |
| Apply: validate, current, backup, write, verify, rollback | `ApplyEngine.apply` |
| Apply/Reset/Restore previous + diff summary | `BaseFragment.requestChange`, `Ui.confirm`, `restorePrevious` |
| Monitoring lifecycle bound | `Ticker` started in `onStart`, stopped in `onStop` |
| Tools: kernel info, root checker, read-only sysfs, properties, system info, history, backup/restore, diagnostics | `ToolsFragment`, `SysfsBrowserActivity` |
| No free root terminal | absent by design; sysfs browser is read-only |
| Unit tests without a device | `app/src/test/java/com/ditz/vkm/**` |
| CI artifacts | `.github/workflows/android-ci.yml` → `VKM-debug.apk`, `VKM-release-unsigned.apk` |
| No secrets in source | no keystore, no token; release is unsigned |

## 3. Test coverage

| Test | Asserts |
| --- | --- |
| `NodeSpecTest` | range, driver allow-list, read-only rejection, shell metacharacter rejection, path whitelist |
| `ApplyEngineTest` | success + backup of previous, batch rollback on failure, kernel-ignored value detection, invalid range abort, missing node abort, no-op same value, empty plan, unsafe path |
| `ProfileTest` | JSON round-trip, traversal rejection, command injection rejection, name validation, value count limit, missing values |
| `CpuClusterParseTest` | cpulist range/mixed parsing, garbage, frequency list, governor split |
| `SuShellTest` | real `sh` execution: stdout + exit 0, stderr + exit 7, timeout kill under 3 s, missing binary |

Tests use fake `NodeAccess`/`Backup` and a real POSIX shell instead of `su`, so
they run on the CI runner with no rooted device.

## 4. Verified in CI

CI result and artifact hashes are recorded per run in `CI-REPORT.md` inside the
`VKM-apk` artifact. Local verification was limited to source review because no
Android SDK exists on the workstation by policy.

## 5. Known limits

- Device test on X6886 is pending: cluster count, GPU node availability and
  thermal zone naming must be confirmed on hardware.
- GPU write controls only appear when writable devfreq nodes exist; the stock
  MediaTek gpufreq tables are read-only.
- Core hotplug, LMKD, thermal trips, kernel flashing, scripts, per-app profiles
  and boot persistence are deliberately out of scope.
- Profiles are applied manually; VKM never registers a boot receiver.

## 6. Safety review

- Writes restricted to `/sys/**` and `/proc/sys/**`; block devices, partitions
  and boot images are unreachable.
- Values are single-token, length limited, and must come from the driver list
  when the driver publishes one.
- No shell string is built from user text; the validated path and value are
  passed as separate `printf` arguments.
- Every write is read back; a mismatch or failure rolls back the entire batch.
- No daemon, service, worker, alarm, wakelock or boot hook anywhere in the
  manifest or code.
