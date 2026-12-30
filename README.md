# Zazen Solitaire

[![CI](https://github.com/rprouse/solitaire/actions/workflows/ci.yml/badge.svg)](https://github.com/rprouse/solitaire/actions/workflows/ci.yml)

A calm, ad-free solitaire collection for Android, written in Kotlin and Jetpack Compose. It starts with FreeCell, and more games will follow. The name is a working title.

**Status:** early development. FreeCell can be played by tapping or dragging cards. The game in progress is saved automatically, along with your statistics. For what is still to come, see the [checklist](docs/checklist.md).

## Building

You need JDK 17 or newer and the Android SDK with platform 37.2. Set `ANDROID_HOME`, or put `sdk.dir` in `local.properties`.

```
./gradlew :app:installDebug      # build and install on a connected device
./gradlew :engine:test           # game rules tests
./gradlew :app:testDebugUnitTest # UI tests, no device needed
```

On Windows, use `.\gradlew` in PowerShell.

## Documentation

- [Architecture](docs/architecture.md)
- [FreeCell rules](docs/freecell.md)
- [Roadmap](docs/roadmap.md)
- [Feature checklist](docs/checklist.md)

## License

[MIT](LICENSE)
