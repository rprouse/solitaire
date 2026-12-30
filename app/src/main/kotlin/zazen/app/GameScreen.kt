package zazen.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(viewModel: GameViewModel = viewModel()) {
    val session = viewModel.session

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.deal_title, session.dealNumber)) },
                actions = {
                    TextButton(onClick = viewModel::undo, enabled = session.canUndo && !session.isWon) {
                        Text(stringResource(R.string.undo))
                    }
                    TextButton(onClick = viewModel::newGame) {
                        Text(stringResource(R.string.new_game))
                    }
                },
            )
        },
    ) { padding ->
        Board(session, viewModel::onCardTapped, viewModel::play, Modifier.padding(padding))
    }

    if (session.isWon) {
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
