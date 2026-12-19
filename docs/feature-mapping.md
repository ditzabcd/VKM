# VKM feature mapping

Reference: FKM 7.0.48 (`com.franco.kernel`). VKM package: `com.ditz.vkm`.
Status values: **Implemented** (shipped in this repo), **Partial**, **Unsupported
by device** (rendered as such at runtime), **Out of scope**.

| Feature | Purpose | Reference mechanism | Root | VKM implementation | X6886 compatibility | Status |
| --- | --- | --- | --- | --- | --- | --- |
| Dashboard | identity + live state | fragment reads props + `utils.health` monitors | read mostly no | `HomeFragment`, `DeviceRepository`, `BatteryReader`, `ThermalManager` | works | Implemented |
| Kernel info | release/build/ABI/SELinux | read props + `/proc/version` | no | `DeviceInfo`, Tools → Kernel information | works | Implemented |
| Root detection | detect root manager | libsu `Shell` | yes (probe) | `RootManager`, `RootProvider` (KSU Next/KSU/Magisk/APatch/unknown) | works | Implemented |
| Root command layer | run commands | libsu shell + timeout | yes | `RootShell`/`SuShell`, 8 s default timeout, stdout/stderr/exit/timeout/cancel | works | Implemented |
| CPU cluster detection | group by policy | `/sys/devices/system/cpu/cpufreq/policyN` | no | `CpuCluster.discover` | 2–3 clusters on MT6789 | Implemented |
| CPU frequencies | min/max/available/current | `scaling_*_freq`, `scaling_available_frequencies` | write yes | `NodeSpec.integer` with driver allow-list | driver dependent | Implemented |
| CPU governor | select governor | `scaling_governor`, `scaling_available_governors` | write yes | `NodeSpec.choice` + dialog | schedutil/interactive/etc. | Implemented |
| CPU usage | per-core load | `/proc/stat` deltas | no | `CpuLoad` | works | Implemented |
| CPU temperature | SoC temp | thermal zones | no | `ThermalManager.cpuTemperature` | zone naming varies | Partial |
| Core online/offline | hotplug | `/sys/devices/system/cpu/cpuN/online` | write yes | read-only display only | unsafe to expose | Out of scope (write) |
| Scheduler tuning | EAS/HMP knobs | `/proc/sys/kernel/sched_*` | write yes | not exposed (device risk) | unknown | Out of scope |
| GPU detection | find GPU nodes | devfreq/mali/kgsl/kernel-gpu probes | no | `GpuManager` (devfreq → MTK gpufreq → /sys/kernel/gpu) | MTK gpufreqv2 | Implemented |
| GPU frequency | read/write freq | devfreq `cur/min/max_freq` | write yes | `GpuInfo` specs, only when devfreq nodes exist | read-only on stock MTK | Partial |
| GPU load | utilisation | `utilization`/`load`/`busy_time`,`ged` | no | `GpuManager.readUtil` | `gpu_loading` if present | Partial |
| GPU governor | select gov | devfreq governor | write yes | only when both nodes exist | often absent | Partial |
| RAM info | total/avail/cached/swap | `/proc/meminfo`, `/proc/swaps` | no | `MemoryManager` | works | Implemented |
| Zram info | size/algorithm | `/sys/block/zram0/*` | no | `MemoryManager` | works | Implemented |
| swappiness | vm tunable | `/proc/sys/vm/swappiness` | write yes | `NodeSpec.integer` 0–200 | works | Implemented |
| vfs_cache_pressure | vm tunable | `/proc/sys/vm/vfs_cache_pressure` | write yes | 0–1000 | works | Implemented |
| dirty ratios | vm tunables | `/proc/sys/vm/dirty_*_ratio` | write yes | 0–100 | works | Implemented |
| LMK / minfree | low memory killer | `lowmemorykiller/parameters/minfree` | write yes | not exposed | Android LMKD risk | Out of scope |
| Block devices | scheduler/read ahead | `/sys/block/*/queue/*` | write yes | `IoManager` (skips loop/ram/zram) | works | Implemented |
| Thermal zones | list sensors | `/sys/class/thermal/*` | no | `ThermalManager.zones` | works | Implemented |
| Battery info | level/status/temp/current | `BatteryManager` | no | `BatteryReader` | works | Implemented |
| Profiles | save/apply/edit/delete | Room/JSON per-app profiles | write yes | `Profile`, `ProfileFactory`, `ProfileRepository`, `ProfilesActivity` | device-derived | Implemented |
| Apply engine | safe writes | shell writes | yes | `ApplyEngine`: validate → backup → write → verify → rollback | works | Implemented |
| Restore previous | undo last change | prefs | yes | `BaselineStore` + restore action per page/settings | works | Implemented |
| Config backup | export node values | JSON docs | file | Tools → backup/restore (SAF, JSON) | works | Implemented |
| Live monitoring | real time values | services/workers | read | `Ticker` bound to fragment start/stop | works | Implemented |
| Sysfs browser | inspect nodes | custom tunables | read | `SysfsBrowserActivity`, read-only, no shell | works | Implemented |
| Property viewer | system props | prefs/build.prop editor | no | `getprop` filtered, read-only | works | Implemented |
| Command history | audit writes | — | no | `Prefs` ring buffer (60) | works | Implemented |
| Diagnostics | support info | — | no | Tools → diagnostics | works | Implemented |
| Kernel flashing | flash image | `Flasher`, WorkManager | yes | not implemented | — | Out of scope |
| Scripts manager | run user scripts | `ScriptsManager` | yes | not implemented (arbitrary root shell) | — | Out of scope |
| Per-app profiles | per-package tuning | usage stats + service | yes | not implemented | — | Out of scope |
| Display colour control | kcal/klapse | sysfs modules | yes | absent on X6886 | no | Unsupported by device |
| Wake lock blockers | block wakelocks | `/sys/kernel/debug/wakeup_sources` | yes | not implemented | — | Out of scope |
| Quick tiles / widgets | shortcuts | services + AppWidget | yes | not implemented | — | Out of scope |
| Boot persistence | apply on boot | `BootReceiver`, workers | yes | intentionally absent (user applies manually) | — | Out of scope |
