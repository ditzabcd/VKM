# VKM 2.0 rebase plan and GPL provenance

## Source audit

- SmartPack Kernel Manager (`https://github.com/SmartPack/SmartPack-Kernel-Manager`, GPL-3.0)
  was cloned at commit `c886fc8` (v17.7, 401 files) and inspected before rewriting.
- Its architecture is an older Kernel Adiutor–era Java/AppCompat/preference app with
  dated Gradle setup. Copying the structure wholesale would keep obsolete UI and
  lifecycle patterns, so VKM 2.0 keeps the GPL-3.0 licence/attribution and harvests
  sysfs concepts (CPU policy discovery, I/O queue tuning, thermal/VM/GPU monitoring)
  into a fresh Java 17 + Material 3 Views architecture.
- FKM was used only as a behavioural/path reference for MediaTek GPU and thermal
  discovery. No FKM code or resources were copied.
- VKM 1.x (Kotlin/Compose) history remains in this repository's git history.

## New architecture

- `com.ditz.vkm.core`: root engine (`RootShell`/`CommandRunner`), path validation,
  validated sysfs/procfs I/O, `SafeConfig` with read-back verification and rollback,
  `ChangeLog`, `Profiles`/`ProfileCodec`, `Prefs`.
- `com.ditz.vkm.hw`: pure parsers and dynamic discovery for CPU, MediaTek-first GPU
  (Mali devfreq, `/sys/kernel/gpu`, GPUFreq v2, GED), memory, storage, thermal,
  battery, display, input, sound, network and kernel info.
- `com.ditz.vkm.ui`: programmatic Views pages with shared `RowView` controls,
  lifecycle-aware live polling, and original Void Minimal Dark Material styling.
- No services, receivers, daemons, boot hooks, background jobs or network permission.

## GPL compliance

- `LICENSE` retains the GPL-3.0 text and copyright notices.
- `NOTICE` records SmartPack Kernel Manager, prior MKM, and VKM modifications.
- Source is distributed with the APK artifact; no signing keys are stored in the repo.
- FKM is not a source-code dependency; only public behaviour/path observations were used.
