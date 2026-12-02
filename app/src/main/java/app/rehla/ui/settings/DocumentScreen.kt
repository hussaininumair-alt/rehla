package app.rehla.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.rehla.R
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.ui.common.BackTopBar

/** Plain-text pages: credits & attribution, privacy, terms. Each is a list of (heading, body) pairs. */
@Composable
fun DocumentScreen(doc: String, contentPadding: PaddingValues, onBack: () -> Unit) {
    val (title, sections) = when (doc) {
        "privacy" -> R.string.privacy_policy to listOf(
            R.string.privacy_h1 to R.string.privacy_b1, R.string.privacy_h2 to R.string.privacy_b2,
            R.string.privacy_h3 to R.string.privacy_b3, R.string.privacy_h4 to R.string.privacy_b4,
        )
        "terms" -> R.string.terms to listOf(
            R.string.terms_h1 to R.string.terms_b1, R.string.terms_h2 to R.string.terms_b2, R.string.terms_h3 to R.string.terms_b3,
        )
        else -> R.string.credits to listOf(
            R.string.credits_h1 to R.string.credits_b1, R.string.credits_h6 to R.string.credits_b6, R.string.credits_h2 to R.string.credits_b2,
            R.string.credits_h3 to R.string.credits_b3, R.string.credits_h4 to R.string.credits_b4,
            R.string.credits_h5 to R.string.credits_b5,
        )
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(title), onBack = onBack)
        LazyColumn(contentPadding = contentPadding) {
            sections.forEach { (h, b) ->
                item {
                    Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.s)) {
                        Text(stringResource(h), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(b), style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary,
                            modifier = Modifier.padding(top = Space.xxs))
                    }
                }
            }
        }
    }
}
