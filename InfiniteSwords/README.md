# INFINITE SWORDS 3D

A native Android sword-merging game prototype built with Kotlin and OpenGL ES 2.0.

## Current gameplay
- Start with two identical Tier 1 swords.
- Merge consumes two swords of the same tier and creates one sword of the next tier.
- Summon additional Tier 1 swords with coins; earn coins from the forge.
- Tier 5, 10, and later milestones award shards.
- Inventory, coins, and shards persist locally between launches.

## Visuals
- A rotating, polygonal 3D sword rendered with OpenGL ES.
- Procedural blade, guard, grip, pommel, gems, and tier ornaments.
- Sword silhouettes are generated from neural-network design parameters: blade width/length/profile, guard geometry, grip, pommel, gem layout, runes, and ornaments.
- A compact 4-10-12 feed-forward neural model runs locally on the phone. On first launch it downloads a small weights file (~4 KB) from this repository and caches it in app-private storage; later launches run without internet.
- If the first download is unavailable, the game falls back to its built-in procedural design until the model can be downloaded.

## Build an APK
Requirements: JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0, Gradle 8.9.

Open this directory in Android Studio or run:
`gradle --no-daemon :app:assembleDebug`

The GitHub Actions workflow at `.github/workflows/infinite-swords-apk.yml` builds a debug APK and uploads it as an artifact. If a commit made through an integration does not trigger Actions automatically, open the repository's **Actions** tab and run **Build Android APK** manually.

## Planned work
- Add proper multi-sword inventory selection and a polished merge animation.
- Expand the local design model with more distinct fantasy families, material shaders, and individual sword seeds per inventory item.
- Add sound, haptics, quests, balancing, and offline progression.
- Optional server-side AI-assisted model generation can be added later. No API key should be embedded in the Android app.

This is an early playable prototype, not a finished release build.
