# Lumen Reel 3.0.0

Reel is a native Android TV layout for the existing launcher. It uses the same controller, app pins, CineLive links, TV Listings permission and update source as Classic. Select Control → More settings → Switch to Classic to go back. Classic offers Switch to Reel in Control Center.

## Remote

- Home opens on Resume. Left and Right choose a title. OK plays it. Up selects Details. Up again selects Search, then Right selects Control. Menu on a title opens quick actions.
- Down opens shortcuts for up to two pinned apps, Movies, Shows and All apps. In All apps, Menu toggles pinning. Hold OK to put an app first.
- In Movies and Shows, Left and Right change titles. Up and Down change categories. Back returns Home.
- In Search, move past the right edge of the keyboard to reach matches. Back returns to the keyboard.
- In Control, select a wallpaper a second time to restore Reel lighting. More settings retains legacy settings. The Classic background selector affects Classic. Any remote key wakes Reel from idle.

## Build and verification

Use JDK 17, Android SDK 34 and Build Tools 34.0.0.

```sh
./gradlew :app:testDebugUnitTest :app:assemblePreview :app:assembleRelease
```

Preview uses the debug signing configuration and package com.liquidglass.tvlauncher.reelpreview. It has no HOME filter and disables update downloads. Grant it TV Listings separately when testing CineLive. Its settings are isolated.

Release uses com.liquidglass.tvlauncher, version code 19. The release output is unsigned. On the computer holding the original key, run the following with ANDROID_HOME set and enter passwords at the prompts.

```sh
tools/sign-reel.sh /absolute/path/to/original-keystore alias
```

The script checks the APK identity and exports Lumen-v3.0.0.apk only when its verified signer matches v2.1.2. Never commit signing keys. For a release, attach just the verified production APK and the walkthrough to the v3.0.0 release. The updater selects the first APK asset.

Before publishing, test an upgrade from v2.1.2 on real hardware. Check Home focus after TV Listings refresh, exact movie and episode resume, fast repeated D-pad movement, wallpaper toggling, idle wake, app pinning and launcher recovery.
