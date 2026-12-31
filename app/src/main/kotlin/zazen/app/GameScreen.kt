package zazen.app

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import zazen.engine.GameSession

@Composable
fun GameScreen(viewModel: GameViewModel, onOpen: (Screen) -> Unit) {
    val session = viewModel.session
    val haptics = LocalHapticFeedback.current
    var showStuck by remember(session) { mutableStateOf(false) }
    var landed by remember(session) { mutableStateOf(false) }
    LaunchedEffect(session) {
        // Messages wait for the last cards to land.
        session.lastTurn?.let { pause(Choreography.duration(it)) }
        landed = true
        if (session.isWon && !viewModel.celebrated) {
            haptics.performHapticFeedback(Haptics.Win)
            viewModel.celebrate()
        }
        showStuck = session.isStuck
    }
    var askBeforeLeaving by rememberSaveable { mutableStateOf(false) }

    ClearScaffold(
        title = {
            // Small enough to leave room for the buttons on narrow phones.
            Column {
                Text(
                    stringResource(R.string.deal_title, session.dealNumber),
                    maxLines = 1,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    pluralStringResource(R.plurals.moves, session.moveCount, session.moveCount),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        actions = {
            if (viewModel.hints) {
                IconButton(onClick = viewModel::askForHint, enabled = !session.isWon && viewModel.hint != Hint.Thinking) {
                    Icon(painterResource(R.drawable.ic_hint), stringResource(R.string.hint))
                }
            }
            IconButton(onClick = viewModel::undo, enabled = session.canUndo && !session.isWon) {
                Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.undo))
            }
            IconButton(onClick = viewModel::redo, enabled = session.canRedo) {
                Icon(painterResource(R.drawable.ic_redo), stringResource(R.string.redo))
            }
            TextButton(
                onClick = { if (viewModel.isUnfinished) askBeforeLeaving = true else viewModel.newGame() },
            ) {
                Text(stringResource(R.string.new_game))
            }
            OverflowMenu(onOpen)
        },
    ) { padding ->
        // Fades in once the ring has formed. Already visible when coming back to a finished game.
        val messageAlpha = animateFloatAsState(
            if (viewModel.celebrated) 1f else 0f,
            if (viewModel.celebrated) tween(600, delayMillis = Choreography.RING) else snap(),
            label = "win message",
        )
        val messageVisible by remember { derivedStateOf { messageAlpha.value > 0f } }
        Board(
            session,
            viewModel::onCardTapped,
            viewModel::play,
            Modifier.padding(padding),
            hint = (viewModel.hint as? Hint.Play)?.move,
            ringContent = if (!viewModel.celebrated) null else {
                {
                    if (messageVisible) {
                        WinMessage(session, viewModel::newGame, Modifier.graphicsLayer { alpha = messageAlpha.value })
                    }
                }
            },
        )
    }

    if (askBeforeLeaving) {
        AbandonDialog(
            onNewDeal = {
                askBeforeLeaving = false
                viewModel.newGame()
            },
            onRestart = {
                askBeforeLeaving = false
                viewModel.restart()
            },
            onCancel = { askBeforeLeaving = false },
        )
    }

    if (showStuck) {
        StuckDialog(
            title = R.string.stuck_title,
            message = R.string.stuck_message,
            onUndo = viewModel::undo,
            onRestart = viewModel::restart,
            onNewDeal = viewModel::newGame,
            onDismiss = { showStuck = false },
        )
    }

    when (viewModel.hint) {
        Hint.Unwinnable -> if (landed) StuckDialog(
            title = R.string.unwinnable_title,
            message = R.string.unwinnable_message,
            onUndo = viewModel::undo,
            onRestart = viewModel::restart,
            onNewDeal = viewModel::newGame,
            onDismiss = viewModel::dismissHint,
        )
        Hint.Unknown -> AlertDialog(
            onDismissRequest = viewModel::dismissHint,
            title = { Text(stringResource(R.string.no_hint_title)) },
            text = { Text(stringResource(R.string.no_hint_message)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissHint) { Text(stringResource(R.string.ok)) }
            },
        )
        is Hint.Play, Hint.Thinking, null -> Unit
    }
}

@Composable
private fun WinMessage(session: GameSession, onNewDeal: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.won_title),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            pluralStringResource(R.plurals.won_message, session.moveCount, session.dealNumber, session.moveCount),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onNewDeal) { Text(stringResource(R.string.new_deal)) }
    }
}

private val menuItems = listOf(
    R.string.statistics to Screen.STATISTICS,
    R.string.settings to Screen.SETTINGS,
    R.string.how_to_play to Screen.HELP,
    R.string.about to Screen.ABOUT,
)

@Composable
private fun OverflowMenu(onOpen: (Screen) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.menu))
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            for ((label, screen) in menuItems) {
                DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { onOpen(screen) })
            }
        }
    }
}

@Composable
private fun AbandonDialog(onNewDeal: () -> Unit, onRestart: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.abandon_title)) },
        text = { Text(stringResource(R.string.abandon_message)) },
        confirmButton = {
            TextButton(onClick = onNewDeal) { Text(stringResource(R.string.new_deal)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = onRestart) { Text(stringResource(R.string.restart)) }
            }
        },
    )
}

/** Can be dismissed, to look over the table and undo from there. */
@Composable
private fun StuckDialog(
    @StringRes title: Int,
    @StringRes message: Int,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onNewDeal: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(message)) },
        confirmButton = {
            TextButton(onClick = onUndo) { Text(stringResource(R.string.undo)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onNewDeal) { Text(stringResource(R.string.new_deal)) }
                TextButton(onClick = onRestart) { Text(stringResource(R.string.restart)) }
            }
        },
    )
}
