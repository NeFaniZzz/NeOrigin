# NeOrigin

**Language:** [Русский](README.md) | English

An LSPosed module for **OriginOS 5 / OriginOS 6** devices that extends system functionality and adds UI customization.

> Status: `0.6.6 beta` (some experimental features are marked as unstable in the app).

## Features

### Dynamic Island (Origin Island / SuperX)
- **Third-party music players**: displays playback from third-party players in Dynamic Island, on the lock screen, and on AOD (`Spotify`, `Yandex Music`, `VK`, etc.).
- **3D cover flip**: track artwork flip animation with soft oscillation when switching tracks.
- **Download progress**: shows active downloads from browsers, Google Play, and download managers, along with exit animations into the island in Vivo Launcher.
- **System events**: flashlight indicator with one-tap toggle, charging / FlashCharge popups, Bluetooth TWS headphones connection with battery level, camera/microphone indicators, and LSPosed module install/update notifications.
- **Island notifications**: timers and stopwatches, VoIP calls, taxi and delivery updates, and SMS OTP codes with one-tap copy.
- **Visual customization**: progress ring styles, island border/edge glow, ambient spot glow, and custom background for the expanded island card.

### Google Search & Circle to Search
- Launch **Circle to Search** by holding the Home button, holding the bottom gesture bar, or using the Quick Settings tile.
- Unlock Live Translate in Circle to Search (Google App).
- Launch **Google Assistant / Gemini** by holding the power button.

### Control Center, Shade & Power Menu
- **PowerMenu++**: extended power menu (adds a 4th slider).
- **CenterMenu++**: quick 144 Hz refresh rate switching (including a QS tile) and touch / MEMC settings.
- **Shade & status bar**: notification shade / control center blur radius adjustment and seconds in the status bar clock.

### System Customization
- **NeThemes**: install local `.itz` / `.zip` themes with per-component toggles (icons, wallpaper, lock screen, font, system UI) and theme history.
- **App backgrounds**: set a custom background in Settings, Contacts, Dialer, InCallUI, and Messages.
- **System font**: replace the system font from `.ttf` / `.otf` files with live preview and font history.
- **About Phone**: custom header banner and device spec overrides in Settings.

### Root Actions
- Fast **Soft Reboot** (restarts the Android runtime without a full reboot), plus `SystemUI` and music widget restarts.

## Requirements

- A Vivo / iQOO device running **OriginOS 5** or **OriginOS 6** (Android 9+ / `minSdk 28`, `targetSdk 34`).
- **LSPosed** (Zygisk / Riru).
- **Root** (Magisk / KernelSU / APatch) for features like applying themes, switching to 144 Hz, and restarting system services.

## Installation & Setup

1. Install the APK and enable **NeOrigin** in LSPosed Manager.
2. Make sure the recommended system packages are selected in Scope (defined by the module automatically, including `android`, `com.android.systemui`, `com.vivo.systemuiplugin`, `com.vivo.upslide`, `com.bbk.launcher2`, `com.vivo.musicwidgetmix`, `com.vivo.aod`, `com.android.settings`, `com.google.android.googlequicksearchbox`, etc.).
3. Restart `SystemUI` or perform a Soft Reboot.
4. Open the **NeOrigin** app and configure the modules you need.

Supported app UI languages: Russian, English, Vietnamese.

## Building from Source

The project builds as a single APK module (`:app`).

To build a debug APK:

```bash
./gradlew assembleDebug
```

## Author

- **NeFaniZzz** (Telegram: `NeFaniZzz`)

## License

This code is licensed under [LICENSE](LICENSE):
- Using, modifying, and redistributing the code is permitted with attribution to the original project (**NeOrigin**) and author (**NeFaniZzz**).
- Commercial use, selling, or including the code in proprietary software is prohibited.
