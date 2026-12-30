# Roadmap

## 1. Scaffold (done)

- Gradle project with `engine` and `app` modules
- FreeCell rules, deals, undo and automatic moves, with tests
- Animated board with tap to move
- Continuous integration on GitHub Actions

## 2. FreeCell worth playing daily

- Drag and drop, with cards lifting under the finger and springing to where they land (done)
- Feedback when a tapped card can't move
- Staggered animation for deals, runs and automatic moves
- Save the game in progress, so it survives the app being closed
- Restart the deal, and choose a deal by number
- Tell the player when no moves are left

## 3. Polish

- Settings: automatic moves on or off, left-handed layout, theme
- Statistics: played, won, streaks
- Respect the system's reduced-motion setting, and check TalkBack and large screens
- Win animation, sound and haptics

## 4. Release

- Confirm the name. The application ID is `net.alteridem.solitaire` and can't change after publishing.
- Signing key, kept out of the repository and backed up
- Store listing, privacy policy and content rating
- Check Google Play's current testing rules for new personal accounts, which can delay a first release

## 5. More games

Klondike first, as it brings face-down cards and a stock pile. Spider second, for multiple decks. See [Adding a game](architecture.md#adding-a-game).
