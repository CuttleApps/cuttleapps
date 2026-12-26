// Written by tools/make-palettes.mjs.
package io.github.shoalapps.shoal.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import io.github.shoalapps.shoal.IconChoice

/** The app's colours to go with each icon. Reef's are in Theme.kt. */
internal fun palette(choice: IconChoice, dark: Boolean): ColorScheme? = when (choice) {
    IconChoice.REEF -> null
    IconChoice.OCEAN ->
        if (dark) darkColorScheme(
            primary = Color(0xFFACC7FF), onPrimary = Color(0xFF002F67), primaryContainer = Color(0xFF004492), onPrimaryContainer = Color(0xFFD7E2FF),
            inversePrimary = Color(0xFF005BBE), secondary = Color(0xFFC1C4EB), onSecondary = Color(0xFF2A2E4D), secondaryContainer = Color(0xFF404465),
            onSecondaryContainer = Color(0xFFDFE0FF), tertiary = Color(0xFFCBBFF8), onTertiary = Color(0xFF322958), tertiaryContainer = Color(0xFF494070),
            onTertiaryContainer = Color(0xFFE6DEFF), background = Color(0xFF0F131C), onBackground = Color(0xFFDFE2EF), surface = Color(0xFF0F131C),
            onSurface = Color(0xFFDFE2EF), surfaceVariant = Color(0xFF414753), onSurfaceVariant = Color(0xFFC1C6D6), surfaceTint = Color(0xFFACC7FF),
            inverseSurface = Color(0xFFDFE2EF), inverseOnSurface = Color(0xFF2C303A), outline = Color(0xFF8B909F), outlineVariant = Color(0xFF414753),
            surfaceBright = Color(0xFF353943), surfaceDim = Color(0xFF0F131C), surfaceContainerLowest = Color(0xFF0A0E17), surfaceContainerLow = Color(0xFF171C25),
            surfaceContainer = Color(0xFF1B2029), surfaceContainerHigh = Color(0xFF262A33), surfaceContainerHighest = Color(0xFF31353E),
        )
        else lightColorScheme(
            primary = Color(0xFF005BBE), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFD7E2FF), onPrimaryContainer = Color(0xFF004492),
            inversePrimary = Color(0xFFACC7FF), secondary = Color(0xFF585C7E), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFDFE0FF),
            onSecondaryContainer = Color(0xFF404465), tertiary = Color(0xFF615789), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFE6DEFF),
            onTertiaryContainer = Color(0xFF494070), background = Color(0xFFF9F9FF), onBackground = Color(0xFF171C25), surface = Color(0xFFF9F9FF),
            onSurface = Color(0xFF171C25), surfaceVariant = Color(0xFFDEE2F2), onSurfaceVariant = Color(0xFF414753), surfaceTint = Color(0xFF005BBE),
            inverseSurface = Color(0xFF2C303A), inverseOnSurface = Color(0xFFEDF0FD), outline = Color(0xFF727785), outlineVariant = Color(0xFFC1C6D6),
            surfaceBright = Color(0xFFF9F9FF), surfaceDim = Color(0xFFD7DAE6), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF1F3FF),
            surfaceContainer = Color(0xFFEBEDFA), surfaceContainerHigh = Color(0xFFE5E8F5), surfaceContainerHighest = Color(0xFFDFE2EF),
        )
    IconChoice.CORAL ->
        if (dark) darkColorScheme(
            primary = Color(0xFFFFB59B), onPrimary = Color(0xFF5B1A00), primaryContainer = Color(0xFF812900), onPrimaryContainer = Color(0xFFFFDBCF),
            inversePrimary = Color(0xFFA93800), secondary = Color(0xFFF0BC96), onSecondary = Color(0xFF49290E), secondaryContainer = Color(0xFF633E22),
            onSecondaryContainer = Color(0xFFFFDCC4), tertiary = Color(0xFFF1BD7A), onTertiary = Color(0xFF452B00), tertiaryContainer = Color(0xFF624005),
            onTertiaryContainer = Color(0xFFFFDDB5), background = Color(0xFF1E100B), onBackground = Color(0xFFF9DDD4), surface = Color(0xFF1E100B),
            onSurface = Color(0xFFF9DDD4), surfaceVariant = Color(0xFF58423A), onSurfaceVariant = Color(0xFFDFC0B5), surfaceTint = Color(0xFFFFB59B),
            inverseSurface = Color(0xFFF9DDD4), inverseOnSurface = Color(0xFF3D2D27), outline = Color(0xFFA78B81), outlineVariant = Color(0xFF58423A),
            surfaceBright = Color(0xFF47352F), surfaceDim = Color(0xFF1E100B), surfaceContainerLowest = Color(0xFF180B07), surfaceContainerLow = Color(0xFF271813),
            surfaceContainer = Color(0xFF2B1C17), surfaceContainerHigh = Color(0xFF362621), surfaceContainerHighest = Color(0xFF42312B),
        )
        else lightColorScheme(
            primary = Color(0xFFA93800), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFFFDBCF), onPrimaryContainer = Color(0xFF812900),
            inversePrimary = Color(0xFFFFB59B), secondary = Color(0xFF7D5637), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFFFDCC4),
            onSecondaryContainer = Color(0xFF633E22), tertiary = Color(0xFF7D571D), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFFDDB5),
            onTertiaryContainer = Color(0xFF624005), background = Color(0xFFFFF8F6), onBackground = Color(0xFF271813), surface = Color(0xFFFFF8F6),
            onSurface = Color(0xFF271813), surfaceVariant = Color(0xFFFDDBD1), onSurfaceVariant = Color(0xFF58423A), surfaceTint = Color(0xFFA93800),
            inverseSurface = Color(0xFF3D2D27), inverseOnSurface = Color(0xFFFFEDE8), outline = Color(0xFF8C7168), outlineVariant = Color(0xFFDFC0B5),
            surfaceBright = Color(0xFFFFF8F6), surfaceDim = Color(0xFFF0D4CB), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFF1EC),
            surfaceContainer = Color(0xFFFFE9E3), surfaceContainerHigh = Color(0xFFFFE2D9), surfaceContainerHighest = Color(0xFFF9DDD4),
        )
    IconChoice.URCHIN ->
        if (dark) darkColorScheme(
            primary = Color(0xFFCFBDFE), onPrimary = Color(0xFF36265D), primaryContainer = Color(0xFF4D3D75), onPrimaryContainer = Color(0xFFE9DDFF),
            inversePrimary = Color(0xFF65558F), secondary = Color(0xFFCCC2DB), onSecondary = Color(0xFF332D41), secondaryContainer = Color(0xFF4A4458),
            onSecondaryContainer = Color(0xFFE8DEF8), tertiary = Color(0xFFEFB8C8), onTertiary = Color(0xFF4A2532), tertiaryContainer = Color(0xFF633B48),
            onTertiaryContainer = Color(0xFFFFD9E3), background = Color(0xFF141218), onBackground = Color(0xFFE6E0E9), surface = Color(0xFF141218),
            onSurface = Color(0xFFE6E0E9), surfaceVariant = Color(0xFF49454E), onSurfaceVariant = Color(0xFFCAC4CF), surfaceTint = Color(0xFFCFBDFE),
            inverseSurface = Color(0xFFE6E0E9), inverseOnSurface = Color(0xFF322F35), outline = Color(0xFF948F99), outlineVariant = Color(0xFF49454E),
            surfaceBright = Color(0xFF3B383E), surfaceDim = Color(0xFF141218), surfaceContainerLowest = Color(0xFF0F0D13), surfaceContainerLow = Color(0xFF1D1B20),
            surfaceContainer = Color(0xFF211F24), surfaceContainerHigh = Color(0xFF2B292F), surfaceContainerHighest = Color(0xFF36343A),
        )
        else lightColorScheme(
            primary = Color(0xFF65558F), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFE9DDFF), onPrimaryContainer = Color(0xFF4D3D75),
            inversePrimary = Color(0xFFCFBDFE), secondary = Color(0xFF625B70), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFE8DEF8),
            onSecondaryContainer = Color(0xFF4A4458), tertiary = Color(0xFF7E5260), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFFD9E3),
            onTertiaryContainer = Color(0xFF633B48), background = Color(0xFFFDF7FF), onBackground = Color(0xFF1D1B20), surface = Color(0xFFFDF7FF),
            onSurface = Color(0xFF1D1B20), surfaceVariant = Color(0xFFE7E0EB), onSurfaceVariant = Color(0xFF49454E), surfaceTint = Color(0xFF65558F),
            inverseSurface = Color(0xFF322F35), inverseOnSurface = Color(0xFFF5EFF7), outline = Color(0xFF7A757F), outlineVariant = Color(0xFFCAC4CF),
            surfaceBright = Color(0xFFFDF7FF), surfaceDim = Color(0xFFDED8E0), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF8F2FA),
            surfaceContainer = Color(0xFFF2ECF4), surfaceContainerHigh = Color(0xFFECE6EE), surfaceContainerHighest = Color(0xFFE6E0E9),
        )
    IconChoice.ANEMONE ->
        if (dark) darkColorScheme(
            primary = Color(0xFFFFB0C9), onPrimary = Color(0xFF650034), primaryContainer = Color(0xFF8E004B), onPrimaryContainer = Color(0xFFFFD9E2),
            inversePrimary = Color(0xFFB90064), secondary = Color(0xFFF3B7BD), onSecondary = Color(0xFF4B252A), secondaryContainer = Color(0xFF653A40),
            onSecondaryContainer = Color(0xFFFFD9DC), tertiary = Color(0xFFFFB4AB), onTertiary = Color(0xFF53201C), tertiaryContainer = Color(0xFF6F3631),
            onTertiaryContainer = Color(0xFFFFDAD6), background = Color(0xFF1D1014), onBackground = Color(0xFFF6DCE2), surface = Color(0xFF1D1014),
            onSurface = Color(0xFFF6DCE2), surfaceVariant = Color(0xFF564147), onSurfaceVariant = Color(0xFFDCBFC6), surfaceTint = Color(0xFFFFB0C9),
            inverseSurface = Color(0xFFF6DCE2), inverseOnSurface = Color(0xFF3C2C31), outline = Color(0xFFA48A91), outlineVariant = Color(0xFF564147),
            surfaceBright = Color(0xFF453539), surfaceDim = Color(0xFF1D1014), surfaceContainerLowest = Color(0xFF170B0F), surfaceContainerLow = Color(0xFF25181C),
            surfaceContainer = Color(0xFF2A1C20), surfaceContainerHigh = Color(0xFF35262A), surfaceContainerHighest = Color(0xFF403135),
        )
        else lightColorScheme(
            primary = Color(0xFFB90064), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFFFD9E2), onPrimaryContainer = Color(0xFF8E004B),
            inversePrimary = Color(0xFFFFB0C9), secondary = Color(0xFF805157), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFFFD9DC),
            onSecondaryContainer = Color(0xFF653A40), tertiary = Color(0xFF8B4D47), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFFDAD6),
            onTertiaryContainer = Color(0xFF6F3631), background = Color(0xFFFFF8F8), onBackground = Color(0xFF25181C), surface = Color(0xFFFFF8F8),
            onSurface = Color(0xFF25181C), surfaceVariant = Color(0xFFF9DBE2), onSurfaceVariant = Color(0xFF564147), surfaceTint = Color(0xFFB90064),
            inverseSurface = Color(0xFF3C2C31), inverseOnSurface = Color(0xFFFFECF0), outline = Color(0xFF897177), outlineVariant = Color(0xFFDCBFC6),
            surfaceBright = Color(0xFFFFF8F8), surfaceDim = Color(0xFFEDD4D9), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFF0F2),
            surfaceContainer = Color(0xFFFFE8ED), surfaceContainerHigh = Color(0xFFFBE2E7), surfaceContainerHighest = Color(0xFFF6DCE2),
        )
    IconChoice.KELP ->
        if (dark) darkColorScheme(
            primary = Color(0xFFA6D700), onPrimary = Color(0xFF273500), primaryContainer = Color(0xFF3A4D00), onPrimaryContainer = Color(0xFFBEF500),
            inversePrimary = Color(0xFF4E6700), secondary = Color(0xFFB6CEA3), onSecondary = Color(0xFF233517), secondaryContainer = Color(0xFF384C2B),
            onSecondaryContainer = Color(0xFFD2EABD), tertiary = Color(0xFFA2D2A4), onTertiary = Color(0xFF0B3817), tertiaryContainer = Color(0xFF24502C),
            onTertiaryContainer = Color(0xFFBEEFBE), background = Color(0xFF111509), onBackground = Color(0xFFE2E4D0), surface = Color(0xFF111509),
            onSurface = Color(0xFFE2E4D0), surfaceVariant = Color(0xFF444937), onSurfaceVariant = Color(0xFFC4C9B1), surfaceTint = Color(0xFFA6D700),
            inverseSurface = Color(0xFFE2E4D0), inverseOnSurface = Color(0xFF2E3224), outline = Color(0xFF8E937D), outlineVariant = Color(0xFF444937),
            surfaceBright = Color(0xFF373B2C), surfaceDim = Color(0xFF111509), surfaceContainerLowest = Color(0xFF0C0F05), surfaceContainerLow = Color(0xFF1A1D10),
            surfaceContainer = Color(0xFF1E2114), surfaceContainerHigh = Color(0xFF282B1E), surfaceContainerHighest = Color(0xFF333628),
        )
        else lightColorScheme(
            primary = Color(0xFF4E6700), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFBEF500), onPrimaryContainer = Color(0xFF3A4D00),
            inversePrimary = Color(0xFFA6D700), secondary = Color(0xFF506441), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFD2EABD),
            onSecondaryContainer = Color(0xFF384C2B), tertiary = Color(0xFF3C6842), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFBEEFBE),
            onTertiaryContainer = Color(0xFF24502C), background = Color(0xFFF9FBE6), onBackground = Color(0xFF1A1D10), surface = Color(0xFFF9FBE6),
            onSurface = Color(0xFF1A1D10), surfaceVariant = Color(0xFFE1E5CC), onSurfaceVariant = Color(0xFF444937), surfaceTint = Color(0xFF4E6700),
            inverseSurface = Color(0xFF2E3224), inverseOnSurface = Color(0xFFF0F3DE), outline = Color(0xFF757965), outlineVariant = Color(0xFFC4C9B1),
            surfaceBright = Color(0xFFF9FBE6), surfaceDim = Color(0xFFD9DCC8), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF3F5E1),
            surfaceContainer = Color(0xFFEDF0DB), surfaceContainerHigh = Color(0xFFE7EAD5), surfaceContainerHighest = Color(0xFFE2E4D0),
        )
    IconChoice.DEEP ->
        if (dark) darkColorScheme(
            primary = Color(0xFF8BD0EF), onPrimary = Color(0xFF003546), primaryContainer = Color(0xFF004D64), onPrimaryContainer = Color(0xFFBDE9FF),
            inversePrimary = Color(0xFF116682), secondary = Color(0xFFB4CAD6), onSecondary = Color(0xFF1F333C), secondaryContainer = Color(0xFF354A53),
            onSecondaryContainer = Color(0xFFD0E6F2), tertiary = Color(0xFFC6C2EA), onTertiary = Color(0xFF2E2D4D), tertiaryContainer = Color(0xFF454364),
            onTertiaryContainer = Color(0xFFE3DFFF), background = Color(0xFF0F1417), onBackground = Color(0xFFDFE3E7), surface = Color(0xFF0F1417),
            onSurface = Color(0xFFDFE3E7), surfaceVariant = Color(0xFF40484C), onSurfaceVariant = Color(0xFFC0C8CD), surfaceTint = Color(0xFF8BD0EF),
            inverseSurface = Color(0xFFDFE3E7), inverseOnSurface = Color(0xFF2C3134), outline = Color(0xFF8A9297), outlineVariant = Color(0xFF40484C),
            surfaceBright = Color(0xFF353A3D), surfaceDim = Color(0xFF0F1417), surfaceContainerLowest = Color(0xFF0A0F11), surfaceContainerLow = Color(0xFF171C1F),
            surfaceContainer = Color(0xFF1B2023), surfaceContainerHigh = Color(0xFF262B2D), surfaceContainerHighest = Color(0xFF303538),
        )
        else lightColorScheme(
            primary = Color(0xFF116682), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFBDE9FF), onPrimaryContainer = Color(0xFF004D64),
            inversePrimary = Color(0xFF8BD0EF), secondary = Color(0xFF4D616C), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFD0E6F2),
            onSecondaryContainer = Color(0xFF354A53), tertiary = Color(0xFF5D5B7D), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFE3DFFF),
            onTertiaryContainer = Color(0xFF454364), background = Color(0xFFF6FAFD), onBackground = Color(0xFF171C1F), surface = Color(0xFFF6FAFD),
            onSurface = Color(0xFF171C1F), surfaceVariant = Color(0xFFDCE4E9), onSurfaceVariant = Color(0xFF40484C), surfaceTint = Color(0xFF116682),
            inverseSurface = Color(0xFF2C3134), inverseOnSurface = Color(0xFFEDF1F5), outline = Color(0xFF70787D), outlineVariant = Color(0xFFC0C8CD),
            surfaceBright = Color(0xFFF6FAFD), surfaceDim = Color(0xFFD6DBDE), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF0F4F8),
            surfaceContainer = Color(0xFFEAEEF2), surfaceContainerHigh = Color(0xFFE4E9EC), surfaceContainerHighest = Color(0xFFDFE3E7),
        )
}
