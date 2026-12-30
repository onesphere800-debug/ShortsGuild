# ShortsGuild

ShortsGuild is a native Android workspace for creating and organizing YouTube Shorts.

## Implemented
- Kotlin + Jetpack Compose Android app shell
- Five sections: Home, Create, Library, Brand and Publish
- Creator Studio script editor
- Android document picker for selecting a video
- Hindi text-to-speech preview using the device's installed voice
- Local draft persistence for script and selected video URI
- GitHub Actions workflow to compile a debug Android build

## Build
Requires JDK 17, Android SDK (API 35) and Gradle 8.9.

```bash
gradle assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Roadmap
1. Video playback, trimming and timeline editor
2. Timed subtitles and caption styling
3. 9:16 video rendering and export
4. Saved brand identities and reusable templates
5. Secure YouTube OAuth, uploads and scheduling

## Notes
- Hindi speech preview uses the Hindi voice installed on the Android device. Voice availability varies by device.
- Drafts are currently stored locally on the device.
- Video rendering, automatic caption timing, cloud sync and YouTube publishing are not implemented yet.
- Never commit API keys, OAuth secrets or other credentials.
