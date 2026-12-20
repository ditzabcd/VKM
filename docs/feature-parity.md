# VKM feature parity audit

Status vocabulary: `implemented` = code exists and is wired in the UI;
`read-only` = displayed only when the kernel exposes it; `unsupported` = safely
classified and never shown as a working control; `mock-tested` = covered by host
unit tests with pure parsers/mock backend. **X6886 live status is pending user
installation and the hardware checklist; no claim of device verification is made.**

| Feature | Reference | Kernel interface / source | Root need | MediaTek compat | Implementation | X6886 test status |
| --- | --- | --- | --- | --- | --- | --- |
| Dashboard identity/root | FKM/SmartPack home | `Build`, `/proc/version`, `su` probe | probe uses root | generic | implemented | not tested live |
| CPU topology/clusters | SmartPack CPU | `/sys/devices/system/cpu/cpufreq/policy*` | read: maybe; write: yes | MTK cpufreq policies | implemented | not tested live |
| CPU per-cluster governor/min/max | SmartPack/FKM | `scaling_{governor,min_freq,max_freq}` | yes | MTK hybrid policies | implemented, mock-tested validators | not tested live |
| CPU online state | SmartPack | `cpuN/online` | yes | generic | read-only | not tested live |
| CPU scheduler/boost | FKM | no validated generic node | — | unknown | unsupported | not tested live |
| GPU discovery | FKM/old VKM | devfreq Mali, `/sys/kernel/gpu`, `/proc/gpufreqv2`, GED | yes for vendor nodes | Mali MTK first | implemented | not tested live |
| GPU current freq precedence | old VKM verified knowledge | `gpufreq_status` → GED `current_freqency` → devfreq | yes | MTK | implemented, parser mock-tested | not tested live |
| GPU utilisation | old VKM/FKM | GED `gpu_utilization`, `gpu_load/gpu_busy` | yes | MTK | implemented | not tested live |
| GPU OPP table | FKM/old VKM | `gpufreq_status`, GED tables, devfreq `available_frequencies` | yes | MTK | implemented, parser mock-tested | not tested live |
| GPU governor/min/max | FKM | devfreq `governor/min_freq/max_freq`, `/sys/kernel/gpu/gpu_*` | yes | MTK | implemented when path exists | not tested live |
| GPU target OPP index | FKM reference | `/proc/gpufreqv2/fix_target_opp_index` | yes | MTK | implemented, marked unverified | not tested live |
| Memory info | SmartPack | `/proc/meminfo`, `/proc/swaps` | read: maybe | generic | implemented, parser mock-tested | not tested live |
| Zram info | old VKM | `/sys/block/zram0/*` | yes | MTK | read-only, no reconfigure | not tested live |
| VM tunables | SmartPack/old VKM | `/proc/sys/vm/{swappiness,vfs_cache_pressure,dirty_*}` | yes | generic | implemented, verified rollback path mock-tested | not tested live |
| PSI memory pressure | SmartPack | `/proc/pressure/memory` | read: maybe | generic | read-only | not tested live |
| Storage devices/I/O stats | SmartPack | `/sys/block/*/queue/*`, `stat` | yes | generic/MTK | read-only + scheduler/read-ahead controls when exposed | not tested live |
| Storage destructive ops | — | none | — | — | unsupported by design | — |
| Thermal zones/temps | SmartPack/old VKM | `/sys/class/thermal/thermal_zone*/{type,temp}` | yes | MTK | implemented, parser mock-tested | not tested live |
| Thermal history | SmartPack | in-memory page history | no | generic | implemented, active page only | not tested live |
| Thermal protection toggles | old VKM had stop-engine code | removed | — | — | unsupported/removed | — |
| Battery telemetry | SmartPack/old VKM | `/sys/class/power_supply/*` | read: maybe | MTK | implemented | not tested live |
| Charging controls | FKM/SmartPack | charge limit / charging enable if present | yes | device dependent | only when path exists | not tested live |
| Display/backlight | SmartPack | `/sys/class/backlight/*` | yes | generic | read-only + unverified brightness control | not tested live |
| Input/touch nodes | old VKM/FKM ref | known `/sys/android_touch`, `/proc/touchpanel` paths | yes | MTK/device | discovered only, unverified controls | not tested live |
| Sound | SmartPack | `/proc/asound/cards`, `/sys/class/sound` | read: maybe | generic | read-only; no invented gains | not tested live |
| Network TCP congestion | SmartPack | `/proc/sys/net/ipv4/tcp_*`, `/sys/class/net/*` | yes for write | generic | implemented when list exists | not tested live |
| Kernel info/wakeup sources | SmartPack | `/proc/*`, `/sys/fs/selinux/*` | read: maybe | generic | read-only | not tested live |
| Safe config/rollback | VKM requirement | `SafeConfig` backend | yes | generic | implemented, mock-tested | n/a (host test) |
| Profiles/backups/reset/history | VKM requirement | app-private JSON + ChangeLog | yes for apply | generic | implemented, codec mock-tested | not tested live |
| Hardware audit export | VKM requirement | `Hardware.auditMap` JSON | yes for full read | generic | implemented | not tested live |
| Script manager / boot-time config | prior VKM services | none | — | — | unsupported by design (no free-form shell/daemons) | — |
| Custom controllers | FKM/old VKM | none validated | — | — | unsupported | — |

## Host tests added

- `CoreTest`: value/path validation, SafeConfig apply/verify/rollback with mock backend,
  profile JSON round-trip.
- `CommandRunnerTest`: stdout/stderr/exit-code capture and hard timeout.
- `HardwareParsersTest`: meminfo parsing/used memory, CPU list/stat utilization,
  MediaTek GPU status/GED formats, thermal/battery unit conversion.
- `ProfilesTest`: profile save/replace/delete, apply with captured originals,
  reset defaults, read-only rejection and backup restore with mock backend.

Mock tests do not prove real sysfs permissions or driver acceptance on X6886.
