# FreeCell rules

Four free cells, four foundations and eight columns, with all cards dealt face up.

- **Columns** build down in alternating colours. Any card can go in an empty column.
- **Free cells** hold one card each.
- **Foundations** build up by suit from the ace. Each suit has a fixed place.

## Choices

**Moving runs.** An ordered run moves in one go if it could have been moved one card at a time using empty free cells and columns. The limit is (empty free cells + 1) × 2^(empty columns), not counting the destination column.

**Foundations are final.** Cards can't come back off a foundation. Some versions allow it; undo covers most of the need.

**Automatic moves.** After each move, cards that can no longer be useful go to the foundations. That means aces, twos, and any card whose opposite-colour cards one rank lower are all home already. They are part of the same undo step as the move that released them. They can be switched off in the settings.

**Automatic finish.** Once every remaining card can go home without any other move, the game finishes itself, again within the same undo step. This happens even with automatic moves switched off, because the game is already won.

**Tapping** moves the card, and everything on top of it, to the first of these that is legal: a foundation, an occupied column, a free cell, an empty column.

**Dragging** lifts a card and the ordered run on top of it. On release the run goes to the legal pile it covers most, as long as it covers at least a quarter of a card there. Otherwise it springs back.

**Running out of moves** means exactly that: no card can legally go anywhere. A game can be unwinnable well before then, which asking for a hint will tell.

**Hints** show the next move of a way to win that the solver has found. It isn't always the shortest way. If every line of play has been tried and none wins, the hint says so instead. The game doesn't volunteer this, as it would give away that the last move was a mistake, unless the player turns on the warning in the settings. The warning comes once, when the game becomes lost, and not again unless the player undoes past that point. It stays silent when the solver gives up. Hints don't affect the statistics. They can be switched off in the settings, which hides the button; the warning is a separate choice.

**Wins and losses.** A deal counts as lost when the player leaves it for a new one after making a move, even if that move was undone. Restarting isn't a loss, and a deal counts once however often it is restarted.

**Deal numbers** use the shuffle shared by many FreeCell programs, so deal 1 here is deal 1 elsewhere. New games pick from 1 to 32,000, leaving out 11,982, the only one of those known to be unsolvable.
