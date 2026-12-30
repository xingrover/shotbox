package com.shotbox.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing and radius scale. */
object ShotBoxDimens {
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp

    val Radius12 = RoundedCornerShape(12.dp)
    val Radius16 = RoundedCornerShape(16.dp)
    val Radius20 = RoundedCornerShape(20.dp)
    val Radius24 = RoundedCornerShape(24.dp)

    /** 1dp hairline drawn between stacked surfaces (bottom bar, list rows). */
    val Hairline = 1.dp

    val ScreenHorizontal = Space24
    val TopBarHeight = 64.dp
}
