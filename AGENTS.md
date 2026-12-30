# AGENTS.md

Zazen Solitaire: an MIT-licensed, Android-only solitaire app in Kotlin and Jetpack Compose. FreeCell first, other games later.

## Layout

- `engine/`: pure Kotlin game rules, package `zazen.engine`
- `app/`: Compose UI, package `zazen.app`
- `docs/`: architecture, rules and roadmap. All plan documents go here.

## Commands

- Check everything: `./gradlew :engine:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
- Engine only (fast): `./gradlew :engine:test`
- Install on a device: `./gradlew :app:installDebug`
- `:app:testDebugUnitTest` also writes `app/build/screenshots/board.png`. Look at it after changing the UI.

## Rules

- `engine` must not depend on Android or Compose. Game rules never go in `app`.
- Engine state is immutable. Moves return new state; undo restores an old one.
- Cards are direct children of the single layout in `Board.kt`, never of a pile composable. Nesting them breaks animation between piles.
- Card positions come only from `BoardLayout`, as a pure function of game state. Don't animate a move by hand: change the state and let the cards follow.
- Read animated values inside `graphicsLayer {}`, not during composition.
- Every rule needs an engine test. The published layouts of deals 1 and 617 must keep passing, or deal numbers stop matching other FreeCell games.
- Colours come from `MaterialTheme.colorScheme` or `LocalTableColors`, never as literals in a composable. Check changes in both themes.
- User-visible text goes in `strings.xml`.
- AGP has Kotlin support built in, so don't add the `kotlin-android` plugin.
- Dependency versions live in `gradle/libs.versions.toml`.

## Licensing

The About screen credits every library that ships. When adding a dependency, check its licence and those it brings in with `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`, and update `libraries_summary` in `strings.xml`.

Everything shipped must be compatible with MIT. Don't add GPL or LGPL card art, fonts or sounds. Don't use Microsoft names or branding in the app or store listing.
