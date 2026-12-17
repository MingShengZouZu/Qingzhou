package com.smbbrowser.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass

/**
 * Qingzhou native-free liquid glass bottom sheet surface.
 *
 * Replaces Material 3 ModalBottomSheet with asymmetric Day/Night liquid glass:
 * - Light: sunlit snow-jade frosted sheet with soft top bevel.
 * - Dark: smoked obsidian crystal sheet with moonlight-to-plum rim & luminous top filament.
 */
@Composable
fun QingzhouSheetDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val g = LocalQingzhouGlass.current
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val sheetBrush = Brush.verticalGradient(listOf(g.sheetTop, g.sheetBottom))
    val rimBrush = Brush.linearGradient(listOf(g.rimStart, g.rimMid, g.rimEnd))

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            decorFitsSystemWindows = false,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest,
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = dragOffsetY.coerceAtLeast(0f)
                    }
                    .clip(sheetShape)
                    .background(sheetBrush, sheetShape)
                    .drawWithContent {
                        drawContent()
                        val sheenInset = size.width * 0.12f
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, g.topSheen, Color.Transparent),
                                startX = sheenInset,
                                endX = size.width - sheenInset,
                            ),
                            start = Offset(sheenInset, 0.8.dp.toPx()),
                            end = Offset(size.width - sheenInset, 0.8.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    .border(width = 0.85.dp, brush = rimBrush, shape = sheetShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetY > 110f) {
                                            onDismissRequest()
                                        }
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = { dragOffsetY = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                                    },
                                )
                            }
                            .padding(top = 10.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (g.isDark) {
                                        Color(0x52BEE0FF)
                                    } else {
                                        Color(0x331A3A58)
                                    },
                                ),
                        )
                    }
                    content()
                }
            }
        }
        }
    }
}
