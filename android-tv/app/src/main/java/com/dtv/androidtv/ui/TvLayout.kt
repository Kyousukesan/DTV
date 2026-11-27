package com.dtv.androidtv.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

/**
 * 10-foot / overscan-safe spacing. Avoids edge-clipped focus rings on TVs.
 * No mouse/hover assumptions — spacing is for DPAD readability only.
 */
object TvLayout {
    val SafeHorizontal = 48.dp
    val SafeVertical = 32.dp
    val RailCollapsedWidth = 76.dp
    val RailExpandedWidth = 188.dp
    val RowSpacing = 22.dp
    val CardSpacing = 16.dp
    val SectionTitleBottom = 10.dp
    val SectionGap = 14.dp
    val ButtonPaddingH = 18.dp
    val ButtonPaddingV = 10.dp
    val HeaderBottom = 16.dp

    val ScreenPadding = PaddingValues(
        start = SafeHorizontal,
        top = SafeVertical,
        end = SafeHorizontal,
        bottom = SafeVertical,
    )

    /** Right-hand content padding when paired with the left Navigation Rail. */
    val ContentPadding = PaddingValues(
        start = 24.dp,
        top = SafeVertical,
        end = SafeHorizontal,
        bottom = SafeVertical,
    )

    val RowContentPadding = PaddingValues(horizontal = 4.dp)
}
