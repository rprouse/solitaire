package zazen.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel

private enum class Screen { GAME, STATISTICS, SETTINGS }

/** The whole app: the game, and the screens reached from its menu. */
@Composable
fun ZazenApp(viewModel: GameViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.GAME) }
    val back = { screen = Screen.GAME }
    BackHandler(enabled = screen != Screen.GAME, onBack = back)

    val haptics = if (viewModel.haptics) LocalHapticFeedback.current else NoHaptics
    CompositionLocalProvider(LocalHapticFeedback provides haptics) {
        when (screen) {
            Screen.GAME -> GameScreen(
                viewModel,
                onStatistics = { screen = Screen.STATISTICS },
                onSettings = { screen = Screen.SETTINGS },
            )
            Screen.STATISTICS -> StatisticsScreen(viewModel.statistics, back)
            Screen.SETTINGS -> SettingsScreen(
                autoMoves = viewModel.autoMoves,
                onAutoMovesChange = viewModel::changeAutoMoves,
                haptics = viewModel.haptics,
                onHapticsChange = viewModel::changeHaptics,
                onBack = back,
            )
        }
    }
}

/** The frame shared by every screen other than the game: a title, a back button and scrolling content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            content = content,
        )
    }
}
