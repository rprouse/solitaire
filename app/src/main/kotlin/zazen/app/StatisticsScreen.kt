package zazen.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import zazen.engine.Statistics

@Composable
fun StatisticsScreen(statistics: Statistics, onBack: () -> Unit) {
    MenuScreen(stringResource(R.string.statistics), onBack) {
        StatisticRow(stringResource(R.string.played), statistics.played.toString())
        StatisticRow(stringResource(R.string.won), statistics.won.toString())
        StatisticRow(
            stringResource(R.string.win_rate),
            statistics.winRate?.let { stringResource(R.string.percent, it) } ?: stringResource(R.string.not_available),
        )
        StatisticRow(stringResource(R.string.current_streak), statistics.currentStreak.toString())
        StatisticRow(stringResource(R.string.best_streak), statistics.bestStreak.toString())
        Text(
            stringResource(R.string.statistics_note),
            Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun StatisticRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}
