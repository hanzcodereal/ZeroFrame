package com.hanzdev.zeroframe.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.hanzdev.zeroframe.data.model.DarkModeOption
import com.hanzdev.zeroframe.data.model.ThemePalette

val ZeroFrameChamferSmallShape = CutCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 2.dp)
val ZeroFrameChamferMediumShape = CutCornerShape(topStart = 14.dp, topEnd = 3.dp, bottomEnd = 14.dp, bottomStart = 3.dp)
val ZeroFrameChamferLargeShape = CutCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 4.dp)

val ZeroFrameShapes = Shapes(
    extraSmall = ZeroFrameChamferSmallShape,
    small = CutCornerShape(topStart = 10.dp, topEnd = 2.dp, bottomEnd = 10.dp, bottomStart = 2.dp),
    medium = ZeroFrameChamferMediumShape,
    large = ZeroFrameChamferLargeShape,
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ZeroFrameTheme(
    palette: ThemePalette = ThemePalette.LAVENDER_MINT,
    darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = true
    val colorScheme = ZeroFrameDarkColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZeroFrameTypography,
        shapes = ZeroFrameShapes,
        content = content
    )
}

