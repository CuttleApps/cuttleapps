@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.shoal.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The website's button: round ends that tighten while it's pressed. */
@Composable
internal fun Pill(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, colours: ButtonColors = ButtonDefaults.buttonColors(),
    height: Dp = 48.dp, content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) height * .28f else height / 2, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
    Button(
        onClick, modifier.heightIn(min = height), enabled, RoundedCornerShape(corner.coerceAtLeast(0.dp)), colours,
        contentPadding = PaddingValues(horizontal = if (height >= BIG) 28.dp else 20.dp), interactionSource = source, content = content,
    )
}

/** The height of a screen's main button. */
internal val BIG = 64.dp
/** Between panels, and around them. */
internal val GAP = 8.dp
internal val EDGE = 12.dp
internal val Panel = RoundedCornerShape(28.dp)
internal val BigPanel = RoundedCornerShape(32.dp)
