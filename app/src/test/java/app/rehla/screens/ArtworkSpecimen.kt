package app.rehla.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.rehla.core.artwork.CollectionArt
import app.rehla.core.artwork.CollectionMotif
import app.rehla.core.artwork.PlaylistArt
import app.rehla.core.artwork.ReadAlongArt
import app.rehla.core.artwork.ReciterArt
import app.rehla.core.artwork.SurahArt
import org.junit.Test

class ArtworkSpecimen : ScreenshotBase() {
    @Test fun specimen() = shot("40_artwork_specimen") {
        val r = RoundedCornerShape(12.dp)
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SurahArt(18, true, Modifier.size(120.dp), "الكهف", shape = r)
                SurahArt(2, false, Modifier.size(120.dp), "البقرة", shape = r)
                SurahArt(36, true, Modifier.size(120.dp), "يس", shape = r)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SurahArt(55, false, Modifier.size(120.dp), "الرحمن", shape = r)
                ReciterArt(7, "ع", Modifier.size(120.dp).clip(r), 44)
                ReciterArt(3, "م", Modifier.size(120.dp).clip(r), 44)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CollectionArt(CollectionMotif.Arcade, 1, Modifier.size(120.dp).clip(r))
                CollectionArt(CollectionMotif.Grooves, 2, Modifier.size(120.dp).clip(r))
                CollectionArt(CollectionMotif.Ribbons, 3, Modifier.size(120.dp).clip(r))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CollectionArt(CollectionMotif.Ruled, 4, Modifier.size(120.dp).clip(r))
                CollectionArt(CollectionMotif.Juz, 5, Modifier.size(120.dp).clip(r))
                CollectionArt(CollectionMotif.Interlace, 6, Modifier.size(120.dp).clip(r))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CollectionArt(CollectionMotif.Stars, 7, Modifier.size(120.dp).clip(r))
                PlaylistArt(listOf(67 to true, 32 to true, 112 to true, 2 to false), 1, Modifier.size(120.dp).clip(r))
                ReadAlongArt(8, Modifier.size(120.dp).clip(r))
            }
            CollectionArt(CollectionMotif.Mihrab, 9, Modifier.width(380.dp).height(150.dp).clip(r))
        }
    }
}
