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

enum class Screen { GAME, STATISTICS, SETTINGS, HELP, ABOUT, MIT_LICENSE, APACHE_LICENSE }

private val Screen.parent
    get() = when (this) {
        Screen.MIT_LICENSE, Screen.APACHE_LICENSE -> Screen.ABOUT
        else -> Screen.GAME
    }

/** The whole app: the game, and the screens reached from its menu. */
@Composable
fun ZazenApp(viewModel: GameViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.GAME) }
    val back = { screen = screen.parent }
    BackHandler(enabled = screen != Screen.GAME, onBack = back)

    val haptics = if (viewModel.haptics) LocalHapticFeedback.current else NoHaptics
    CompositionLocalProvider(LocalHapticFeedback provides haptics) {
        when (screen) {
            Screen.GAME -> GameScreen(viewModel, onOpen = { screen = it })
            Screen.STATISTICS -> StatisticsScreen(viewModel.statistics, back)
            Screen.SETTINGS -> SettingsScreen(
                autoMoves = viewModel.autoMoves,
                onAutoMovesChange = viewModel::changeAutoMoves,
                haptics = viewModel.haptics,
                onHapticsChange = viewModel::changeHaptics,
                onBack = back,
            )
            Screen.HELP -> HelpScreen(back)
            Screen.ABOUT -> AboutScreen(
                onMitLicense = { screen = Screen.MIT_LICENSE },
                onApacheLicense = { screen = Screen.APACHE_LICENSE },
                onBack = back,
            )
            Screen.MIT_LICENSE -> LicenseScreen(stringResource(R.string.mit_license), R.raw.license_mit, back)
            Screen.APACHE_LICENSE ->
                LicenseScreen(stringResource(R.string.apache_license), R.raw.license_apache, back)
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
