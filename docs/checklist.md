# Feature checklist

What the app needs to be feature complete. Version 1.0 is a polished FreeCell; other games follow. See the [roadmap](roadmap.md) for the order of the stages.

## Done

- [x] FreeCell rules, numbered deals and win detection
- [x] Tap to move
- [x] Drag and drop, including runs
- [x] Unlimited undo
- [x] Safe automatic moves to the foundations
- [x] Continuous integration

## 1.0: playing

- [x] Save the game in progress and restore it, with its undo history, on launch
- [x] Restart the current deal
- [x] Confirm before abandoning a game in progress
- [x] Redo
- [x] Shake a tapped card that can't move
- [x] Say when no moves are left, and offer undo or restart
- [x] Finish automatically once the rest of the game is only moves to the foundations
- [x] Highlight the pile a dragged card would land on
- [x] Hints that lead to a win, or say when the game can no longer be won

## 1.0: look and feel

- [x] Deal cards out one after another
- [x] Stagger runs and automatic moves so each card can be followed
- [x] Win animation
- [x] Haptics on pick up, drop and win
- [x] App icon and splash screen, with the ensō from the sudoku app

## 1.0: settings and statistics

- [x] Settings screen, with choices that persist
- [x] Automatic moves on or off
- [x] Haptics on or off
- [x] Hints on or off
- [x] Warning when a move loses the game, off by default
- [x] Light and dark themes, matching the sudoku app
- [x] Statistics: played, won, win rate, current and best streak
- [x] Move count during play
- [x] How to play
- [x] About screen: version, licence, source link and third-party notices

## 1.0: quality

- [ ] Usable on tablets, foldables and in split screen, where Android ignores the portrait lock
- [ ] Smooth in a release build at 120 Hz on a real phone
- [ ] Starts quickly, with a baseline profile if measurements show it helps

## 1.0: release

- [ ] Final name
- [ ] Signing key created, backed up and kept out of the repository
- [ ] Signed release bundle
- [ ] Privacy policy
- [ ] Store listing, screenshots, content rating and data safety form
- [ ] Google Play testing requirements for the developer account met

## After 1.0: more games

- [ ] Game picker, with a saved game and statistics for each game
- [ ] Klondike, draw one and draw three (needs face-down cards, stock and waste)
- [ ] Spider with one, two and four suits (needs multiple decks)

## After 1.0: accessibility and layout

- [ ] Playable with TalkBack, including which pile a card is in and where it moved
- [ ] Animations respect the system's reduced-motion setting
- [ ] Left-handed layout (foundations on the left)

## Maybe

- [ ] Timer
- [ ] Sound effects
- [ ] Landing and win effects driven by drag velocity
- [ ] Back up statistics to a file

## Not planned

- Choosing a deal by number, or a daily deal. New games are always random.
- Ads, analytics, accounts and in-app purchases.
- Landscape on phones. The app is portrait only.
- A four-colour deck, as FreeCell is built on telling red from black.
- An iOS version.
