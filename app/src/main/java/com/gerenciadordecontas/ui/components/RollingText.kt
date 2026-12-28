package com.gerenciadordecontas.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle

/** Text whose digits roll like an old counter when they change. Needs a style with digits of equal width. */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { index, char ->
            key(text.length - index) { // Counted from the end: the seconds are always the same digit.
                if (char.isDigit()) {
                    AnimatedContent(
                        targetState = char,
                        transitionSpec = {
                            (slideInVertically(tween(260)) { -it / 2 } + fadeIn(tween(260))) togetherWith
                                (slideOutVertically(tween(260)) { it / 2 } + fadeOut(tween(160))) using SizeTransform(clip = false)
                        },
                        label = "digit",
                    ) { Text(it.toString(), style = style, color = color) }
                } else {
                    // The colons of a countdown stay behind the digits.
                    Text(char.toString(), style = style, color = if (char == ':') color.copy(alpha = color.alpha * 0.6f) else color)
                }
            }
        }
    }
}
