# INFINITE SWORDS 3D

Android sword-merging game prototype.

## Build
Open this folder in Android Studio (JDK 17, Android SDK 35), or run:
`gradle :app:assembleDebug`

GitHub Actions builds a debug APK and publishes it as a workflow artifact.

## Current prototype
- Merge button advances sword tiers indefinitely.
- Sword appearance changes with tier and adds visual ornaments.
- Animated starfield, glow, and forge rings.
- Coins and shards counters, saved locally.

## Roadmap
- Replace procedural sword drawing with true 3D models and real-time 3D rendering.
- Add an inventory with two-copy merge validation.
- Add sound, haptics, effects, and progression economy.
- Add optional server-side AI model generation for new sword designs. No AI API key is embedded in the APK.
