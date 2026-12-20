# VKM — Void Kernel Manager

Root kernel manager and system monitor for MediaTek devices (Infinix X6886 /
MT6789 daily driver). Reads sysfs/procfs directly; writes only `/sys/**` and
`/proc/sys/**` through root.

- Kotlin + Jetpack Compose, Material 3, minSdk 24, targetSdk 37.
- Root via KernelSU/su, optional Shizuku path for non-root devices.
- Release APK is signed with the committed `ci/debug.keystore` so version
  upgrades keep working.

## Build

Only built in GitHub Actions (`.github/workflows/android-ci.yml`):

```
./gradlew :app:testReleaseUnitTest :app:assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk`.

## Licence

GPL-3.0. Derived from MKM by Abhay Raj — see `NOTICE` and `LICENSE`.
