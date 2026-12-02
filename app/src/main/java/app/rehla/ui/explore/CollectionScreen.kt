package app.rehla.ui.explore

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.rehla.R
import app.rehla.core.artwork.CollectionArt
import app.rehla.core.designsystem.Radius
import app.rehla.ui.home.collectionMotif
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.dp
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.Space
import app.rehla.data.repo.Collection
import app.rehla.data.repo.Curation
import app.rehla.data.repo.reciters
import app.rehla.ui.LocalApp
import app.rehla.ui.common.BackTopBar
import app.rehla.ui.common.EmptyState
import app.rehla.ui.common.PlaceholderList
import app.rehla.ui.common.SurahRow

fun collectionTitle(c: Collection) = when (c) {
    Collection.Featured -> R.string.collection_featured
    Collection.Classical -> R.string.collection_classical
    Collection.Haramain -> R.string.collection_haramain
    Collection.Mujawwad -> R.string.collection_mujawwad
    Collection.Muallim -> R.string.collection_muallim
    Collection.Complete -> R.string.collection_complete
    Collection.OtherRiwayat -> R.string.collection_other_riwayat
    Collection.ShortSurahs -> R.string.collection_short_surahs
}

fun collectionDescription(c: Collection) = when (c) {
    Collection.Featured -> R.string.collection_featured_desc
    Collection.Classical -> R.string.collection_classical_desc
    Collection.Haramain -> R.string.collection_haramain_desc
    Collection.Mujawwad -> R.string.collection_mujawwad_desc
    Collection.Muallim -> R.string.collection_muallim_desc
    Collection.Complete -> R.string.collection_complete_desc
    Collection.OtherRiwayat -> R.string.collection_other_riwayat_desc
    Collection.ShortSurahs -> R.string.collection_short_surahs_desc
}

@Composable
fun CollectionScreen(
    name: String, contentPadding: PaddingValues, onBack: () -> Unit,
    onOpenReciter: (String) -> Unit, onOpenSurah: (Int) -> Unit,
) {
    val app = LocalApp.current
    val c = Collection.entries.firstOrNull { it.name == name } ?: Collection.Featured
    val catalog by app.catalog.collectAsState()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(onBack = onBack)
        LazyColumn(contentPadding = contentPadding) {
            item {
                Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.xs)) {
                    CollectionArt(collectionMotif(c), c.ordinal + 1, Modifier.fillMaxWidth().height(160.dp).clip(Radius.l))
                    Spacer(Modifier.height(Space.m))
                    Text(stringResource(collectionTitle(c)), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(collectionDescription(c)), style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary)
                }
            }
            if (c == Collection.ShortSurahs) {
                items(Curation.shortSurahs.mapNotNull { app.surahs.get(it) }, key = { it.id }) { s ->
                    SurahRow(s, onClick = { onOpenSurah(s.id) })
                }
            } else {
                val list = catalog?.reciters?.let { c.reciters(it) }
                when {
                    list == null -> item { PlaceholderList() }
                    list.isEmpty() -> item { EmptyState(stringResource(R.string.catalog_unavailable_title)) }
                    else -> items(list, key = { it.id }) { r -> ReciterListRow(r) { onOpenReciter(r.id) } }
                }
            }
        }
    }
}
