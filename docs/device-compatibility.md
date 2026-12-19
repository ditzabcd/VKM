# Device compatibility

Primary device: Infinix HOT 60 Pro+ (X6886), MediaTek MT6789, Android 16
(`X6886-16.3.0.165SP09`), KernelSU Next root, unlocked bootloader.

## Detection results (expected, to be confirmed on device)

| Item | Source | X6886 expectation |
| --- | --- | --- |
| CPU clusters | `/sys/devices/system/cpu/cpufreq/policy*` | 2–3 policies (little/big), ARM64 |
| Frequency lists | `scaling_available_frequencies` | present per policy |
| Governors | `scaling_available_governors` | `schedutil`, `interactive`, `performance`, `powersave` typically |
| CPU load | `/proc/stat` | present |
| Thermal | `/sys/class/thermal/thermal_zone*/` | many zones; SoC zone naming is vendor specific |
| GPU | `/proc/gpufreqv2/gpufreq_status`, `ged` | likely read-only frequency source |
| Memory | `/proc/meminfo`, `/proc/swaps`, `/sys/block/zram0` | zram configured (2 GiB LZ4 on this unit) |
| VM tunables | `/proc/sys/vm/{swappiness, vfs_cache_pressure, dirty_*}` | present |
| Block queues | `/sys/block/*/queue/{scheduler, read_ahead_kb}` | present, `dm-*` and `sda`-class devices |
| Battery | `BatteryManager` | present |

## Generic support

Any rooted Android 8+ (minSdk 26) device that exposes:

- `cpufreq` policies for CPU control;
- one of the GPU probe families for GPU info;
- `/proc/sys/vm` for memory tuning;
- `/sys/block/*/queue` for I/O.

Devices without those nodes render an explicit unsupported card with the reason,
never a fake control.

## Known limits

- `force_green_state`, LK patches, kernel flashing: out of VKM scope. VKM is a
  userspace app; it does not touch boot partitions or bootloader state.
- GPU write controls are hidden on kernels that expose read-only gpufreq tables.
- Core hotplug writes are not exposed on purpose (risk of leaving a device with
  no online core).
- LMKD, `min_free_kbytes`, `extra_free_kbytes` and thermal trip points are not
  exposed: Android memory/thermal management must stay untouched.
- Values are never persisted across reboot by VKM itself; profiles are applied
  manually by the user.

## Root provider notes

- KernelSU Next / KernelSU: `su -c` works, `ksud` detected for version string.
- Magisk: `/data/adb/magisk` detected.
- APatch: `/data/adb/ap` detected.
- Detection is evidence based (uid 0 + provider directories); an unknown root
  implementation still works for reads and writes and is labelled
  "Unknown root".
