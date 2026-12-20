# VKM bug and safety audit

Audit scope: VKM 2.0 Java rewrite (new `core`, `hw`, `ui` packages) and safety
issues found while auditing the prior Kotlin code in git history. No X6886 live
run has been performed in this cycle; host unit tests/CI status is noted below.

| File / location | Cause | Impact | Fix | Test result |
| --- | --- | --- | --- | --- |
| Prior `app/src/main/java/com/ditz/vkm/service/BootApplyService.kt`, `receiver/BootReceiver.kt` | Automatic boot-time tuning and background services/daemons | Unrequested writes and background work at boot | Removed from manifest and source; new app has no services/receivers/daemons; boot config explicitly unsupported | CI run 50598667151 PASS (compile, unit tests, lint, APKs) |
| Prior `shell/ThermalScripts.kt` (`stopThermalEngine`, `setThermalLimit`) | Exposed stopping thermal services, disabling thermal zones and rewriting thermal-engine config | Could disable thermal protection / throttle limits | Removed; Thermal page is read-only monitoring and never disables throttling/zones | source tree audit clean |
| Prior `shell/GpuScripts.kt` (`setGovernor`, `setFrequency`) | Raw `echo "... > path"` shell strings without value/path validation | Shell metacharacter injection/apostrophe break | New `Sysfs.write` requires validated path prefix and `ValueCheck.safeValue` regex, quotes values; `SafeConfig.apply` validates old/new and rolls back on mismatch | `CoreTest` mock-tested; CI run 50598667151 PASS |
| New `core/Sysfs.java` `writablePath` | `/proc/touchpanel/*` discovered on some MTK devices but initially not writable, and generic `/proc` must stay read-only | Input controls would either be wrongly hidden or broader writes unsafe | Explicit limited writable prefixes: `/sys/`, `/proc/sys/`, `/proc/gpufreqv2/`, `/proc/gpufreq/`, `/proc/touchpanel/`; `..`/bad charset rejected | `CoreTest` path assertions |
| New `hw/MemHw.java` / `ui/Pages.java` | First tick of Memory page/summary could show 0 GB because discovery created empty `MemHw` and total row did not call `applyMeminfo` | Misleading initial RAM value | Load meminfo during `Hardware.discover` and apply in total row updater | unit test + CI run 50598667151 PASS |
| New `hw/GpuHw.java` | Devfreq reports Hz while GED/GPUFreq report kHz; mixing units would produce wrong MHz labels/writes | Wrong frequency display or rejected control | `devfreqHz` flag normalizes table to kHz and `freqValues` converts back for devfreq writes; precedence GPUFreq status → GED → devfreq | `HardwareParsersTest` heuristic cases; device verification pending |
| New `ui/Pages.java` `mountFor` / storage | Reading `/proc/mounts` only if bindings registered the path; no binding meant blank filesystem info | Missing filesystem visibility | `/proc/mounts` is registered in `info(...)` binding | CI run 50598667151 PASS (device live test still pending) |
| New `ui/RowView.java` | Only one button was supported per row, making apply/delete actions awkward | Dead/duplicate rows or cramped UI | Added `addActionButton` horizontal action bar; existing `attachButton` kept for single actions | compile/UI check pending CI |
| New `core/SafeConfig.java` | If a driver accepts a write but silently rejects the value, trusting `write` return would report false success | Fake success and inconsistent state | Always read back and compare; on mismatch rewrite old value, re-read and report rollback status; injectable `Backend` for mock tests | `CoreTest.safeConfigRollsBackWhenReadBackMismatches` |
| New `core/Profiles.java` | Dead `PrefsHolder` marker left from draft; backup profile serialization could be malformed when list empty | Noise and fragile JSON construction | Removed dead holder; serialize profiles through `ProfileCodec` and `JSONObject`/`JSONArray` | `CoreTest.profileCodecRoundTripsProfilesAndMaps` |
| New `ui/BasePage.java` refresh loop | Multiple rows could trigger multiple root reads or continue polling after leaving page | Root process spam / background polling | Batches all watched paths into one `Sysfs.readMany` per tick; tick removed in `onPause`/`onDestroyView`; in-flight guard | source audit; device lifecycle checklist pending |
| New `ui/ToolsPage.java` | Free-form script/boot configuration requirements conflict with no-shell-input/no-background directive | Security risk if silently implemented | Explicit unsupported rows with reasons; no free-form shell input or boot hooks | source audit clean |
| Old signing key `ci/debug.keystore` | Committed keystore in repository | Credential exposure / non-reproducible signing | Removed; release APK is unsigned artifact; debug uses standard debug key; no keys in repo | source tree audit clean |

## Remaining known limits

- `GpuHw` unit heuristics and parser tests use synthetic samples; X6886 actual
  values still need live confirmation.
- `lint`/compile/test execution is via GitHub Actions only; final CI result must
  be checked after push.
- No automated instrumented tests (no device attached); checklist in
  `docs/x6886-hardware-map.md` is the live verification gate.
