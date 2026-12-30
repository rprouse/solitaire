package zazen.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(viewModel: GameViewModel, onStatistics: () -> Unit, onSettings: () -> Unit) {
    val session = viewModel.session
    val haptics = LocalHapticFeedback.current
    // Lets the last cards land before a dialog covers them.
    var showEnding by remember(session) { mutableStateOf(false) }
    LaunchedEffect(session) {
        if (session.isWon || session.isStuck) {
            session.lastTurn?.let { pause(Choreography.duration(it)) }
            showEnding = true
            if (session.isWon) haptics.performHapticFeedback(Haptics.Win)
        }
    }
    var askBeforeLeaving by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // Small enough to leave room for the buttons on narrow phones.
                    Text(
                        stringResource(R.string.deal_title, session.dealNumber),
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                actions = {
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
                    OverflowMenu(onStatistics, onSettings)
                },
            )
        },
    ) { padding ->
        Board(session, viewModel::onCardTapped, viewModel::play, Modifier.padding(padding))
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

    if (showEnding && session.isStuck) {
        StuckDialog(
            onUndo = viewModel::undo,
            onRestart = viewModel::restart,
            onNewDeal = viewModel::newGame,
            onDismiss = { showEnding = false },
        )
    }

    if (showEnding && session.isWon) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.won_title)) },
            text = {
                Text(
                    pluralStringResource(
                        R.plurals.won_message,
                        session.moveCount,
                        session.dealNumber,
                        session.moveCount,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::newGame) { Text(stringResource(R.string.new_game)) }
            },
        )
    }
}

@Composable
private fun OverflowMenu(onStatistics: () -> Unit, onSettings: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.menu))
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.statistics)) }, onClick = onStatistics)
            DropdownMenuItem(text = { Text(stringResource(R.string.settings)) }, onClick = onSettings)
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
private fun StuckDialog(onUndo: () -> Unit, onRestart: () -> Unit, onNewDeal: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stuck_title)) },
        text = { Text(stringResource(R.string.stuck_message)) },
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
