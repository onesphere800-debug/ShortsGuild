# ShortsGuild

ShortsGuild is a local-first Android workspace for preparing short-form videos. The current build focuses on script planning, on-device Hindi narration, simple scene-card MP4 export, reusable brand presets and saved projects.

## Current features

- Native Kotlin + Jetpack Compose Android app
- Home, Create, Library, Brand and Publish sections
- Script editor with a basic sentence-based scene outline
- Hindi text-to-speech preview using the voice installed on the Android device
- On-device MP4 scene-card rendering in vertical 9:16 format with burned-in captions
- On-device Hindi narration export where the device TTS and AAC encoder support it
- Four built-in brand palettes and reusable local brand presets
- Import a reference video and sample a palette from a few frames on-device
- Save, load and delete multiple local projects in the Library
- Editable local title, description and hashtag suggestions in the Publish review screen
- GitHub Actions workflow for a debug Android build

## Important limitations

- The renderer creates animated/timed scene cards from text. It does not generate AI footage, animate an imported image, or edit an imported video.
- Imported-video analysis samples colours only. It does not copy a video's typography, logo, transitions, layout or animation.
- Hindi voice quality and availability depend on the speech engine and language data installed on the phone.
- Project drafts and brand presets are stored on this device only; there is no cloud sync or backup.
- YouTube OAuth, direct upload, scheduling and publishing are not implemented. The Publish screen is a review/preparation step only. Nothing is uploaded automatically.
- ChatGPT use is a manual handoff; there is no direct ChatGPT account or paid API integration.

## Zero-cost design

The app's current editing, palette sampling, draft storage and rendering paths are local to the Android device and do not require a paid AI API or cloud-rendering subscription. Device capabilities and storage availability still apply.

## Build

Requires JDK 17, Android SDK API 35 and Gradle 8.9.

```bash
gradle assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Roadmap

1. Improve imported-media editing and timeline controls
2. Improve caption timing and styling
3. Make rendering more robust across Android hardware encoders
4. Add a genuine preview-and-approval publishing workflow
5. Implement secure YouTube OAuth and upload/scheduling only after explicit user approval

## Security

Never commit API keys, OAuth client secrets, access tokens or other credentials.
