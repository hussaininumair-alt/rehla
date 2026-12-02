package app.rehla.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** 4-point spacing scale. Every margin and gap in the app comes from here. */
object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val s = 12.dp
    val m = 16.dp
    val l = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    /** Horizontal page margin. */
    val gutter = 20.dp
    /** Vertical gap between Home sections. */
    val section = 28.dp
}

/** Corner radii. Cards are soft but not pill-shaped; chips and primary buttons are pills. */
object Radius {
    val xs = RoundedCornerShape(8.dp)
    val s = RoundedCornerShape(12.dp)
    val m = RoundedCornerShape(16.dp)
    val l = RoundedCornerShape(24.dp)
    val xl = RoundedCornerShape(32.dp)
    val pill = RoundedCornerShape(50)
}

/** Fixed component sizes. */
object Size {
    val iconS = 18.dp
    val icon = 24.dp
    val touch = 48.dp
    val artworkRow = 56.dp
    val artworkTile = 148.dp
    val avatarS = 40.dp
    val avatarM = 72.dp
    val avatarL = 96.dp
    val featuredHeight = 220.dp
    val bottomBar = 64.dp
    /** Space reserved under scrolling content for the floating bar and mini-player. */
    val chromeClearance = 160.dp
}
