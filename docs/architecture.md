# VKM architecture

## Layers

```
UI (Activities, Fragments, programmatic Material 3 builder)
  |  reads snapshot objects, calls requestChange()
  v
Domain services (device/*, profiles/*)
  |  discovery once per process, refresh on visible screens
  v
Engine (engine/ApplyEngine, engine/BaselineStore)
  |  validate -> backup -> write -> verify -> rollback
  v
Node access (sysfs/NodeAccess)
  |  FileNodeAccess (unprivileged reads)
  |  RootNodeAccess (root reads fallback, writes)
  v
Root gateway (root/RootManager -> RootShell -> SuShell)
```

## Threading

- UI thread: rendering only.
- `Tasks.io`: single background executor for root commands and profile file I/O.
- `Ticker`: `Handler` on the main looper, started in `onStart`, stopped in
  `onStop`. No worker, service or alarm manager.
- Reads during monitoring use `FileNodeAccess` (plain file IO), so a visible
  screen never spawns `su` just to show numbers.

## Discovery

`DeviceRepository` is built lazily once per process:

1. `DeviceInfo.read()` — Build fields, `/proc/version`, SELinux, root probe.
2. `CpuCluster.discover()` — scan `/sys/devices/system/cpu/cpufreq/policy*`,
   compute CPUs from `related_cpus`, frequencies from
   `scaling_available_frequencies`, governors from `scaling_available_governors`.
3. `GpuManager.discover()` — probe devfreq (mali/gpu/g3d/pvr), then MediaTek
   `gpufreq_status`, then `/sys/kernel/gpu`. First match wins; otherwise
   `supported=false`.
4. `MemoryManager.specs()` and `IoManager.devices()` — only nodes that exist.

Dynamic refresh updates cluster frequencies/governors, GPU values, CPU load and
per-core online state.

## Write pipeline

`ApplyEngine.apply(NodeAccess, Backup, List<Change>)`:

1. `spec.validate(value)` — kind, safe characters, range and driver allow-list,
   read-only check, path whitelist.
2. `access.exists(path)`.
3. `access.read(path)` — current value; abort when unreadable.
4. `Backup.put(path, previous)` — persisted in SharedPreferences.
5. `access.write(path, value)` — `printf '%s' 'value' > path` over `su -c`,
   path and value already validated, no user text concatenated.
6. `access.read(path)` — must equal the requested value.
7. Failure at any step: every node changed in this batch is written back to its
   previous value in reverse order and reported as rolled back.

Units are never converted before writing: frequencies are sent in the exact
string the driver reported.

## Profile model

`Profile` is pure Java + `org.json`: name, source, timestamp, and a
`path -> value` map. Import re-validates every path and value; a profile can
contain 128 nodes at most. Built-in profiles are derived from the device, never
from a static table:

- Default: current device snapshot.
- Performance: highest available max frequency, `performance`/`interactive`.
- Balanced: highest max, lowest min, `schedutil`/`interactive`/`ondemand`.
- Battery: second lowest max, lowest min, `powersave`/`conservative`/`schedutil`.

Missing governors or nodes are dropped, not invented. Applying a profile maps
each path back to a live `NodeSpec`, so unsupported settings are skipped and
counted in the confirmation.

## UI

One activity shell (`MainActivity`) with five cached fragments and a bottom
navigation view; fragments are added once and hidden/shown, so tab switches do
not rebuild the tree. All cards, rows and dialogs are produced by `Ui`, which
keeps XML limited to four layouts and avoids a view binding boilerplate layer.

Theme: `Theme.Material3.Dark.NoActionBar`, black background, `#0C0D0F` cards,
1 dp `#23262C` stroke, 20 dp radius, neutral blue-grey accent `#A6C0DC`.
Edge-to-edge insets applied once on the root view.

## Security posture

- No exported components except the launcher activity.
- No permissions requested at all (battery data comes from the sticky
  `ACTION_BATTERY_CHANGED` broadcast).
- No credential or environment capture; shell output is only parsed for the
  values VKM needs.
- Sysfs browser is read-only and never exposes a shell.
- Root shell has a fixed timeout; timed out processes are destroyed.
