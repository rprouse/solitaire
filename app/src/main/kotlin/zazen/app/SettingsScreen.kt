package zazen.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    autoMoves: Boolean,
    onAutoMovesChange: (Boolean) -> Unit,
    hints: Boolean,
    onHintsChange: (Boolean) -> Unit,
    lossWarning: Boolean,
    onLossWarningChange: (Boolean) -> Unit,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    haptics: Boolean,
    onHapticsChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    MenuScreen(stringResource(R.string.settings), onBack) {
        SwitchRow(
            title = stringResource(R.string.auto_moves),
            summary = stringResource(R.string.auto_moves_summary),
            checked = autoMoves,
            onChange = onAutoMovesChange,
        )
        SwitchRow(
            title = stringResource(R.string.hints),
            summary = stringResource(R.string.hints_summary),
            checked = hints,
            onChange = onHintsChange,
        )
        SwitchRow(
            title = stringResource(R.string.loss_warning),
            summary = stringResource(R.string.loss_warning_summary),
            checked = lossWarning,
            onChange = onLossWarningChange,
        )
        SwitchRow(stringResource(R.string.dark_theme), null, darkTheme, onDarkThemeChange)
        SwitchRow(
            title = stringResource(R.string.haptics),
            summary = stringResource(R.string.haptics_summary),
            checked = haptics,
            onChange = onHapticsChange,
        )
    }
}

@Composable
private fun SwitchRow(title: String, summary: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) {
                Text(
                    summary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        // The whole row is the control, so the switch itself takes no input.
        Switch(checked, onCheckedChange = null)
    }
}
