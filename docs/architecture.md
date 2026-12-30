# Architecture

## Why Kotlin and Compose

Solitaire is an animated UI more than a game: 52 mostly static cards that respond to touch. Compose redraws only when something changes, which is kind to the battery, and it provides menus, settings and accessibility. The app is Android-only, so a cross-platform framework would add cost for nothing. Godot was the runner-up.

## Modules

| Module | Contents | Depends on |
|---|---|---|
| `engine` | Cards, piles, rules, deals, undo | Kotlin only |
| `app` | Compose UI and view model | `engine`, AndroidX |

## Engine

- `GameState` is an immutable map from `PileId` to a list of cards, top card last.
- `Ruleset` is one game: how to deal, which moves are legal, when it is won, what a tap should do and which cards can go home automatically.
- `GameSession` adds history. `play` applies a move plus any safe automatic moves as one undo step.

### Solver

`FreeCellSolver` searches the most promising positions first, on a compact copy of the table. It ends in one of three ways: a plan that wins, proof that nothing does, or giving up at `MAX_POSITIONS`. Most deals take a few milliseconds on a desktop.

It repeats the rules of `FreeCell` for speed, so a rule change has to be made in both. The tests play its plans out under the real rules, and compare its verdicts with trying every legal move.

`GameViewModel` runs it in the background when the player asks for a hint, and after each move if the warning about lost games is on. It keeps the plan and follows it for as long as the player does, since a new plan for every hint could go round in circles.

### Saved games

`SavedGame` stores the deal number and the player's moves as a short line of text, and restores a game by replaying them. That keeps the full undo and redo history. Each move also records whether automatic moves were switched on, so changing the setting mid-game is safe. The view model saves the game, statistics and settings together after every change.

Replaying depends on the rules staying the same. If a change to `FreeCell` makes old saves replay differently (automatic moves especially), bump the version in `SavedGame` so they are discarded. An unreadable save starts a new game.

## UI

`GameViewModel` holds the current `GameSession`. `Board` turns its state into a flat list of cards, each with a position from `BoardLayout`, and every card springs towards its position whenever that changes.

Moves, undo and new deals therefore share one animation path. This depends on cards being children of the board and not of their piles: a card keeps its identity when it changes pile.

`Choreography` compares the old and new session and gives cards a cue: when to set off, and whether to leave the table first. New deals are swept away and dealt row by row, runs follow their lead card, and automatic moves wait for the player's move. Undo and restart have no cues, so they happen at once. Input is never blocked while cards are moving.

A win uses the same path: the cards are given new positions in an open ring, an ensō, with the result shown inside it. `GameViewModel.celebrated` makes sure this plays once per win.

Dragging writes to those same positions directly. On release the cards simply spring from wherever they are: to a new pile if the move was legal, or back home if not. If the game state changes mid-drag, for example through undo, the drag is dropped.

Haptics go through Compose's `LocalHapticFeedback` with the names in `Haptics.kt`. `ZazenApp` replaces it with a silent one when the setting is off, so nothing else needs to check.

Animated positions are read inside `graphicsLayer`, so a moving card is redrawn without being recomposed.

## Look

The look is shared with the [sudoku app](https://github.com/rprouse/sudoku): warm earth tones, a sage accent and a watercolour cherry branch in the top right corner, in light and dark. Dark is the default, and the choice is the game's own, not the system's.

`ZazenTheme` maps the palette onto Material's colours, and `LocalTableColors` adds those for cards, table and blossom. `SakuraBranch` redraws the sudoku app's SVG in Compose, because its blur filter has no equivalent before Android 12. It sits behind every screen in `ZazenApp`, so screens use `ClearScaffold` and have no background of their own.

## Adding a game

1. Implement `Ruleset` in `engine`, with tests.
2. Give the app a layout for its piles. `BoardLayout` currently assumes FreeCell's.
3. Add a way to choose the game.

Known gaps, left until a game needs them:

- **Face-down cards** (Klondike, Spider): `GameState` needs to record which cards are hidden.
- **Multiple decks** (Spider): `Card` needs a deck number, because the UI uses the card as its identity.
- **Stock and waste piles** (Klondike): new `PileKind` values, and tapping a pile instead of a card.
