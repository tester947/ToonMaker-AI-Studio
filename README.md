# ToonMaker AI Studio

Video editor + cartoon animation + offline AI assistant, Android first.
Built for 6 GB RAM phones running Android 10 or newer. Everything runs on the device.

This branch is the **first working version** from the blueprint (section 17): create a
project, import two videos and an MP3, place them on the timeline, add background music,
set its volume, preview the result, export a 720p MP4, and save and reopen the project.
Cartoon animation and the local AI build on top of this in later phases.

## Build

Requirements: JDK 17 and the Android SDK (platform 36). Android Studio Narwhal or newer works.

```bash
./gradlew test              # unit tests (timeline engine, AI commands, lip-sync)
./gradlew :app:assembleDebug
```

CI (`.github/workflows/android.yml`) runs both on every pull request and uploads the debug APK.

## Stack

| Part | Technology |
|---|---|
| Language / UI | Kotlin, Jetpack Compose (Material 3) |
| Architecture | MVVM + clean modules, Hilt for DI |
| Database | Room (project metadata, media references, saved timeline JSON) |
| Preview | Media3 ExoPlayer |
| Export | Media3 Transformer (H.264 + AAC MP4) |
| AI runtime | llama.cpp (interface in place, native library not bundled yet) |
| Speech | whisper.cpp (interface in place, native library not bundled yet) |
| Billing / Ads | Google Play Billing 8, Google AdMob |

## Modules

```
app                 Application, MainActivity, 5-tab navigation
core-common         Shared models (Project, MediaAsset), time helpers, entitlements   [pure Kotlin]
core-timeline       Timeline model, edits, reducer, undo/redo, snapping, render plan [pure Kotlin]
core-ai             Structured AI commands, registry, parser, validator, interpreters [pure Kotlin]
core-animation      Characters, actions, expressions, lip-sync mapping                [pure Kotlin]
core-ui             Theme and shared Compose components
core-database       Room database and ProjectRepository
core-media          Media import, preview player, Transformer exporter, storage layout
feature-home        Home screen
feature-projects    All projects, drafts, completed, search, sort, rename, duplicate, delete
feature-editor      Video editor (preview, multi-track timeline, tools) and export screen
feature-ai-chat     AI Studio chat with plan review and "Undo AI changes"
feature-assets      Character library and other asset tabs
feature-animation   Animation Studio (early preview)
feature-profile     Plan status, subscription, storage, model downloads, privacy, help
feature-speech      Speech recognition interface (whisper.cpp) and subtitle builder
feature-billing     Play Billing for the ₹55/month plan
feature-ads         AdMob banner for free users
build-logic         Gradle convention plugins
```

The engines (`core-timeline`, `core-ai`, `core-animation`) have no Android dependency, so
they are fast to unit test and safe to reuse.

## Timeline engine

- All times are **integer microseconds**. Speed and volume are integer percentages so every
  duration stays exact (`durationUs = sourceLength * 100 / speedPercent`).
- Every change is a `TimelineEdit` value applied by the pure `TimelineReducer`. A rejected
  edit (overlap, locked track, out-of-range trim…) never changes anything.
- `TimelineHistory` keeps immutable snapshots, so **every edit is undoable** and an AI plan
  undoes in one step (`TimelineEdit.Composite`).
- Edits are **non-destructive**: clips reference ranges of the user's files; originals are
  never modified or copied.
- `RenderPlanner` turns the timeline into one `RenderPlan` that both the preview player and
  the exporter use, so the preview matches the export.

## AI safety model

The assistant can only produce JSON that decodes into `AiCommand` (see `CommandRegistry`).
`PlanCompiler` validates every command against the project and dry-runs the result with the
same reducer as the editor. Major changes are shown for review before they apply. There is
no path from model output to code, shell or raw media commands.

## Storage

```
<app external files>/ToonMaker/
  projects/ characters/ assets/ audio/
  models/language/ models/speech/
  media_cache/ exports/ temp/
```

Imported media stays where the user picked it (document URIs with persisted read grants).
The editor detects files that were moved or deleted and marks their clips as missing.
Finished exports are also copied to `Movies/ToonMaker` for the gallery.

## Monetization

- Free: basic editing, limited characters, up to 10 projects, ads (after consent).
- Premium: **₹55/month only, no annual plan**. No ads, all characters, 1080p export,
  unlimited projects, AI and speech features.
- Ads never appear in the editor, preview or export.

Before release: create the `toonmaker_premium` subscription with a `monthly` base plan in
the Play Console, add server-side purchase verification, replace the AdMob test ids, and
add Google's User Messaging Platform consent flow.
