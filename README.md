# OriginGlass

True iOS 27-class **Liquid Glass** & **High-Res Dual-Kawase GPU Blur Engine** for **OriginOS 7** (Android 15 / 16, LSPosed `libxposed` API 102).

- **Package:** `io.fyndae.originglass`
- **Current Version:** `1.1.6` (`versionCode = 116`)
- **Platform:** OriginOS 7 (Android 15 / 16) — `minSdkVersion 31`, `targetSdkVersion 35`
- **Live Site:** https://fyndae.github.io/origin-glass/

---

## Features

- **Dual-Kawase GPU Blur (`BlurQuality.java`)**:
  - Upgrades `mBlurLevel` (`0`/`8` → `12` / `0x0C`) in `VivoViewImpl` and SurfaceFlinger `BackgroundBlurDrawable` to switch from `0.10x`/`0.125x` mosaic to native `0.50x`/`0.25x` High-Res Separable Gaussian.
  - Ultra mode Frame-0 NPU bypass across `VivoViewImpl`, `VivoViewRootImplImpl`, `IVivoBlurRender`, and `VivoBlurRender`.
  - Preserves gradient blurs, vibrancy, liquid fusion, and wave effects untouched.
- **Process-Isolated Engines (`src/io/fyndae/originglass/`)**:
  - `ModuleEntry.java` — `XposedModule` entry across `system_server`, `com.android.systemui`, `com.vivo.systemuiplugin`, `:island`, `com.bbk.launcher2`, and 130+ scoped OriginOS packages.
  - `SystemGlass.java`, `AppGlassEngine.java`, `LauncherGlass.java`, `VolumeGlass.java`, `IslandGlass.java`, `IslandLeftShift.java`, `IslandNoticePoster.java`, `IslandNoticeRenderer.java`, `OriginUiBlurBypass.java`, `IntegrityGuard.java`, `SettingsActivity.java`.
- **Live Hot-Reload & AGSL Preview**: Tune parameters in `SettingsActivity` and apply changes live in ~45 ms without rebooting.

---

## Installation

1. Download `OriginGlass_v1.1.6.apk` from [Releases](https://github.com/Fyndae/origin-glass/releases/tag/v1.1.6).
2. Install the APK and enable **OriginGlass** in **LSPosed Manager** (`libxposed` API 101+).
3. Open **OriginGlass Settings** to customize Liquid Glass optics and blur quality.

---

## Build (Gradle-Free)

Run `./build.sh` in the project root:
1. `dexkit`
2. `javac`
3. `r8 + d8`
4. `aapt2`
5. `pack dex + META-INF/xposed`
6. `zipalign` + `apksigner` → `build/OriginGlass.apk`

---

## Credits & License

- **Author / Maintainer:** **Rakibul Islam Rifat / Black Rose (Fyndae)**
- **Copyright:** `Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.`
- **Upstream Base:** [FucSuperX](https://github.com/LuZe0y/FucSuperX) by **LuZe0y** (GPL-3.0)
