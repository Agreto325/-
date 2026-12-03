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
- Sword hue and ornaments evolve with tier; merge triggers a pulse effect.

## Build an APK
Requirements: JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0, Gradle 8.9.

Open this directory in Android Studio or run:
`gradle --no-daemon :app:assembleDebug`

The GitHub Actions workflow at `.github/workflows/infinite-swords-apk.yml` builds a debug APK and uploads it as an artifact. If a commit made through an integration does not trigger Actions automatically, open the repository's **Actions** tab and run **Build Android APK** manually.

## Planned work
- Add proper multi-sword inventory selection and a polished merge animation.
- Expand the sword art into distinct fantasy families, materials, and tier silhouettes.
- Add sound, haptics, quests, balancing, and offline progression.
- Optional server-side AI-assisted model generation can be added later. No API key should be embedded in the Android app.

This is an early playable prototype, not a finished release build.
