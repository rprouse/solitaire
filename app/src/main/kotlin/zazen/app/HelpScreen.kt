package zazen.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val sections = listOf(
    R.string.help_goal_title to R.string.help_goal,
    R.string.help_table_title to R.string.help_table,
    R.string.help_moves_title to R.string.help_moves,
    R.string.help_runs_title to R.string.help_runs,
    R.string.help_controls_title to R.string.help_controls,
    R.string.help_hint_title to R.string.help_hint,
    R.string.help_auto_title to R.string.help_auto,
    R.string.help_tip_title to R.string.help_tip,
)

@Composable
fun HelpScreen(onBack: () -> Unit) {
    MenuScreen(stringResource(R.string.how_to_play), onBack) {
        for ((title, text) in sections) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    stringResource(title),
                    Modifier.semantics { heading() },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
