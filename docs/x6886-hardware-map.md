# X6886 hardware map and live-test checklist

Target device: Infinix HOT 60 Pro+ / X6886 (MediaTek MT6789, Mali GPU), XOS 16
`X6886-16.3.0.165SP09(OP007PF001AZ)`, Android 16, slot B, KernelSU Next root,
kernel `6.12.58-android16-6-Voltaz-V1.1-4k`. Bootloader unlocked; no automatic
reboot/flash is performed by VKM or by development agents.

## Discovered interface map (code paths)

| Subsystem | Primary paths VKM probes | Behaviour |
| --- | --- | --- |
| CPU | `/sys/devices/system/cpu/cpufreq/policy*/{related_cpus,affected_cpus,scaling_driver,scaling_available_governors,scaling_governor,scaling_cur_freq,scaling_min_freq,scaling_max_freq,scaling_available_frequencies,stats/time_in_state}`; `cpuN/online` | dynamic cluster discovery; controls only from reported tables |
| GPU devfreq | `/sys/class/devfreq/*mali*` or `*gpu*` (`cur_freq/min_freq/max_freq/governor/available_governors/available_frequencies/stats/time_in_state`) | Hz normalised to kHz; only selected when readable |
| GPU MTK sysfs | `/sys/kernel/gpu/{gpu_clock,gpu_min_clock,gpu_max_clock,gpu_governor,gpu_available_governor,gpu_freq_table,gpu_load,gpu_busy,gpu_model}` | fallback/control surface when present |
| GPU GPUFreq v2 | `/proc/gpufreqv2/gpufreq_status`, `/proc/gpufreqv2/fix_target_opp_index` | status supplies OPP table/current kHz; target OPP control marked unverified |
| GPU GED | `/sys/kernel/ged/hal/{current_freqency,gpu_utilization,gpu_frequency_table,gpu_freq_table}` | preferred MTK utilisation and fallback current clock |
| Memory | `/proc/meminfo`, `/proc/swaps`, `/proc/pressure/memory`, `/sys/block/zram0/*`, `/proc/sys/vm/{swappiness,vfs_cache_pressure,dirty_ratio,dirty_background_ratio}` | read-only info plus validated VM controls; LMKD untouched |
| Storage | `/sys/block/*/{size,stat,queue/{scheduler,read_ahead_kb,nr_requests,rotational},device/model}` | read-only info; scheduler/read-ahead controls only if exposed; no format/erase |
| Thermal | `/sys/class/thermal/thermal_zone*/{type,temp}`, `/sys/class/thermal/thermal_message/sconfig` | filters non-temperature zones; history only while page resumed; protections untouched |
| Battery | `/sys/class/power_supply/*/{type,capacity,status,temp,voltage_now,current_now,charge_counter,charge_full,charge_full_design,health,technology,cycle_count}` plus charge limit/charging enable only if present | real values only; absent health/tech shown as unavailable |
| Display | `/sys/class/backlight/*/{max_brightness,brightness,actual_brightness}` | read-only info + unverified brightness slider |
| Input | `/proc/bus/input/devices`, known `/sys/android_touch*` and `/proc/touchpanel/*` nodes | discovered nodes only; binary nodes expose unverified switch |
| Sound | `/proc/asound/cards`, `/sys/class/sound` | read-only; no invented gain paths |
| Network | `/proc/sys/net/ipv4/{tcp_available_congestion_control,tcp_congestion_control}`, `/sys/class/net/*/operstate` | dropdown only from available list |
| Kernel | `/proc/{version,cmdline,uptime,modules}`, `/sys/fs/selinux/enforce`, `/proc/sys/kernel/random/entropy_avail`, `/proc/sys/kernel/printk`, `/sys/kernel/debug/wakeup_sources` | read-only visibility; no logging disable |

## Live verification checklist (manual, after user installs APK)

1. Install debug `VKM-debug.apk` (or signed build of your choice). If upgrading
   from the old `vkmdebug`-signed APK, uninstall first because the CI debug key
   differs.
2. Grant root in KernelSU Next; Overview should show `KernelSU Next · uid 0`.
3. CPU: verify cluster count/CPUs, current/min/max, table; test one governor and
   one frequency change, confirm `VERIFIED`, then reset defaults.
4. GPU: confirm Mali base source, real clock moves under load, utilisation,
   OPP table, governor/frequency controls if exposed; record whether target OPP
   index is accepted/rejected and rolled back.
5. Memory/Zram: compare total/available with `/proc/meminfo`; confirm swappiness
   and VFS pressure apply and reset.
6. Storage: verify block devices, scheduler list and read-ahead; confirm no
   destructive operation exists.
7. Thermal: confirm zone list and CPU/GPU/battery temps; confirm history moves
   only while page visible and stops on pause.
8. Battery: confirm level/status/temp/voltage/current; verify missing health/tech
   are shown as unavailable; test charging controls only if rows exist.
9. Display/Input/Sound/Network/Kernel: confirm exposed rows match actual sysfs
   files; mark any unverified write path in the report.
10. Tools: save profile, apply with failure-path check, create backup, restore,
    reset defaults, export audit, inspect history. Confirm no boot receiver,
    service, daemon or background polling after leaving the app.
11. Multi-page lifecycle: switch pages and background app; confirm polling stops
    (no wakelock/notification/background service).

## Known limits / explicitly unverified

- No X6886 live run has been performed for VKM 2.0 yet; all UI/control results
  must be recorded from the checklist above.
- MTK thermal zone labels, GED utilisation value format and `fix_target_opp_index`
  semantics must be confirmed on the device; parser handles common formats but
  cannot prove driver acceptance.
- `gpu_frequency_table`/`gpu_freq_table` unit heuristics are tested only with
  sample strings, not the actual X6886 dump.
- No custom controllers, script runner, boot-time config or kernel logging
  disabling are implemented by design.
