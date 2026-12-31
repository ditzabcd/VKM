# VKM — Void Kernel Manager

MediaTek-first root kernel manager and system monitor for Infinix HOT 60 Pro+
(X6886 / MT6789) and compatible Android kernels. Reads sysfs/procfs directly;
writes only validated `/sys/**` and `/proc/sys/**` paths through a one-shot
root process.

- Java 17, Android SDK 36, minSdk 26, Material Design 3 Views.
- Void Minimal Dark Material UI (dark slate surfaces, sky-blue accent)
  plus an optional light theme.
- Root via KernelSU Next / KernelSU / Magisk / APatch (`su -c` probe and commands).
- No background services, boot receivers, daemons, network permission or telemetry.
- Safe apply: validate → read old → write → read back → verify → rollback on mismatch;
  profiles, backups, reset defaults and change history in app-private storage.
- MediaTek GPU discovery: Mali devfreq, `/sys/kernel/gpu`, GPUFreq v2 and GED.

Version 2.1 refreshes the dashboard, category cards and setting controls. Live
updates preserve control interaction; the current page and scroll position are
restored after activity recreation. Controls are checked against the driver's
choices and write permissions before being enabled. Compatibility depends on
the kernel's exposed interfaces; a universal compatibility percentage is not
verified. See `docs/ui-refresh.md` for changes and validation.

## Pages

Overview dashboard; CPU per-cluster; GPU; Memory; Storage; Thermal; Battery;
Display; Input; Sound; Network; Kernel; Tools; Settings.

## Build (GitHub Actions only)

`.github/workflows/android-ci.yml` runs on JDK 17 + SDK 36:

```
./gradlew :app:compileDebugJavaWithJavac
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebug :app:assembleRelease
```

Artifacts: `VKM-debug.apk`, `VKM-release-unsigned.apk` (unsigned), and build/test
reports. No signing keys are stored in the repository. Because the old
`vkmdebug`-signed key was removed, upgrading from an older signed VKM APK may
require uninstall/reinstall.

## Docs

- `docs/rebase-plan.md` — SmartPack source audit and GPL provenance.
- `docs/feature-parity.md` — feature, interface, status and X6886 test state.
- `docs/x6886-hardware-map.md` — discovered paths and live test checklist.
- `docs/bug-audit.md` — bugs/safety issues, fixes and test state.

## Licence

GPL-3.0. Derived from MKM by Abhay Raj and SmartPack Kernel Manager; see
`NOTICE` and `LICENSE`.
