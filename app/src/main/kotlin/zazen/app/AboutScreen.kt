package zazen.app

import androidx.annotation.RawRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun AboutScreen(onMitLicense: () -> Unit, onApacheLicense: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    val uriHandler = LocalUriHandler.current
    val sourceUrl = stringResource(R.string.source_url)

    MenuScreen(stringResource(R.string.about), onBack) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.version, version),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                stringResource(R.string.about_app),
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        LinkRow(stringResource(R.string.source_code), sourceUrl) {
            try {
                uriHandler.openUri(sourceUrl)
            } catch (_: IllegalArgumentException) {
                // No browser to open it with, but the address is on screen.
            }
        }
        LinkRow(stringResource(R.string.licence), stringResource(R.string.licence_summary), onMitLicense)
        LinkRow(stringResource(R.string.libraries), stringResource(R.string.libraries_summary), onApacheLicense)
    }
}

@Composable
private fun LinkRow(title: String, summary: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
        Text(
            summary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Shows a licence text, which is laid out for 80 columns, as paragraphs that fit the screen. */
@Composable
fun LicenseScreen(title: String, @RawRes text: Int, onBack: () -> Unit) {
    val resources = LocalResources.current
    val paragraphs = remember(resources, text) {
        resources.openRawResource(text).bufferedReader().use { it.readText() }
            .split(Regex("\\r?\\n\\s*\\n"))
            .map { paragraph -> paragraph.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
    }
    MenuScreen(title, onBack) {
        for (paragraph in paragraphs) {
            Text(
                paragraph,
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
