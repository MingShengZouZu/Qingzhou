package com.smbbrowser.app.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.R

/**
 * Asymmetric Day / Night liquid glass design tokens for Qingzhou:
 * - Light (昼 · 晴雪晨光): sunlit translucent snow-porcelain, soft ambient depth, ceramic ink-indigo CTA.
 * - Dark  (夜 · 月映玄晶): smoked obsidian crystal, diagonal moonlight-to-plum refractive rim,
 *   etched luminous-crystal CTA, and subtle internal glow halos.
 */
@Immutable
data class QingzhouGlassTokens(
    val isDark: Boolean,
    // Card & tile translucent glass gradients
    val cardTop: Color,
    val cardBottom: Color,
    val elevatedTop: Color,
    val elevatedBottom: Color,
    val pillTop: Color,
    val pillBottom: Color,
    val sheetTop: Color,
    val sheetBottom: Color,
    val inputFill: Color,
    // Directional 1px refractive rim colors (top-left -> mid -> bottom-right)
    val rimStart: Color,
    val rimMid: Color,
    val rimEnd: Color,
    val topSheen: Color,
    val hairlineDivider: Color,
    // Asymmetric Primary CTA physics
    val primaryBtnTop: Color,
    val primaryBtnBottom: Color,
    val primaryBtnBorder: Color,
    val primaryBtnGlow: Color,
    val primaryBtnContent: Color,
    // Tonal & Danger button physics
    val tonalBtnFill: Color,
    val tonalBtnBorder: Color,
    val tonalBtnContent: Color,
    val dangerBtnFill: Color,
    val dangerBtnBorder: Color,
    val dangerBtnContent: Color,
    // Switch & Slider physics
    val switchCheckedTrack: Color,
    val switchCheckedBorder: Color,
    val switchUncheckedTrack: Color,
    val switchThumbColor: Color,
    val switchThumbGlow: Color,
    val sliderBeamStart: Color,
    val sliderBeamEnd: Color,
    val sliderTrackInactive: Color,
    val sliderThumbCore: Color,
    val sliderThumbRing: Color,
    val sliderThumbGlow: Color,
    // Dock & active indicator physics
    val dockTop: Color,
    val dockBottom: Color,
    val dockIndicatorFill: Color,
    val dockIndicatorBorder: Color,
    val dockIndicatorGlow: Color,
    val dockActiveContent: Color,
    val dockInactiveContent: Color,
)

val LightSunlitGlass = QingzhouGlassTokens(
    isDark = false,
    cardTop = Color(0xC8FFFFFF),
    cardBottom = Color(0x96F7FAFE),
    elevatedTop = Color(0xEBFFFFFF),
    elevatedBottom = Color(0xD8F5F8FD),
    pillTop = Color(0xC2FFFFFF),
    pillBottom = Color(0xA3F8FAFD),
    sheetTop = Color(0xF5FFFFFF),
    sheetBottom = Color(0xECF4F7FC),
    inputFill = Color(0xB8FFFFFF),
    rimStart = Color(0xF5FFFFFF),
    rimMid = Color(0xADDFE7F2),
    rimEnd = Color(0x8CC5D2E3),
    topSheen = Color(0xF2FFFFFF),
    hairlineDivider = Color(0x14152842),
    primaryBtnTop = Color(0xFF275178),
    primaryBtnBottom = Color(0xFF1A3A58),
    primaryBtnBorder = Color(0x40FFFFFF),
    primaryBtnGlow = Color(0x00000000),
    primaryBtnContent = Color(0xFFFFFFFF),
    tonalBtnFill = Color(0x161E4266),
    tonalBtnBorder = Color(0x281E4266),
    tonalBtnContent = Color(0xFF1A3A58),
    dangerBtnFill = Color(0x18C44E67),
    dangerBtnBorder = Color(0x36C44E67),
    dangerBtnContent = Color(0xFFBA3C58),
    switchCheckedTrack = Color(0xFF1E4266),
    switchCheckedBorder = Color(0x00000000),
    switchUncheckedTrack = Color(0xFFD3DCE8),
    switchThumbColor = Color(0xFFFFFFFF),
    switchThumbGlow = Color(0x00000000),
    sliderBeamStart = Color(0xFF275178),
    sliderBeamEnd = Color(0xFF1A3A58),
    sliderTrackInactive = Color(0x241A3A58),
    sliderThumbCore = Color(0xFFFFFFFF),
    sliderThumbRing = Color(0xFF1E4266),
    sliderThumbGlow = Color(0x261E4266),
    dockTop = Color(0xCCFFFFFF),
    dockBottom = Color(0xB3F5F8FC),
    dockIndicatorFill = Color(0xFF1E4266),
    dockIndicatorBorder = Color(0x38FFFFFF),
    dockIndicatorGlow = Color(0x221A3A58),
    dockActiveContent = Color(0xFFFFFFFF),
    dockInactiveContent = Color(0xFF4B5C70),
)

val DarkMoonlitGlass = QingzhouGlassTokens(
    isDark = true,
    cardTop = Color(0x9E162033),
    cardBottom = Color(0x880B101C),
    elevatedTop = Color(0xE8162033),
    elevatedBottom = Color(0xE00B111E),
    pillTop = Color(0xAA131C2E),
    pillBottom = Color(0x960A101B),
    sheetTop = Color(0xF0151F31),
    sheetBottom = Color(0xF50A0F1A),
    inputFill = Color(0x8C101827),
    // Diagonal Moonlight (cool ice-white) -> subtle slate -> Plum Blush refraction
    rimStart = Color(0x5CCCE6FF),
    rimMid = Color(0x1F82B2EB),
    rimEnd = Color(0x3AE892AA),
    topSheen = Color(0x52D8ECFF),
    hairlineDivider = Color(0x1FA8D4FF),
    // Etched Moonlit Luminous Crystal CTA (translucent sapphire glass + crisp glowing rim)
    primaryBtnTop = Color(0x4D7AB8FC),
    primaryBtnBottom = Color(0x30447ECC),
    primaryBtnBorder = Color(0x8CB0DCFF),
    primaryBtnGlow = Color(0x3368AEFA),
    primaryBtnContent = Color(0xFFF2F8FF),
    tonalBtnFill = Color(0x12FFFFFF),
    tonalBtnBorder = Color(0x2EA8D2FF),
    tonalBtnContent = Color(0xFFD0E5FA),
    dangerBtnFill = Color(0x24F27997),
    dangerBtnBorder = Color(0x5CF27997),
    dangerBtnContent = Color(0xFFF9ACC0),
    switchCheckedTrack = Color(0x3D78BAFF),
    switchCheckedBorder = Color(0x85A0D6FF),
    switchUncheckedTrack = Color(0xFF233046),
    switchThumbColor = Color(0xFFEAF5FF),
    switchThumbGlow = Color(0x5980C4FF),
    sliderBeamStart = Color(0xFF5AA6F5),
    sliderBeamEnd = Color(0xFFC8E6FF),
    sliderTrackInactive = Color(0x22FFFFFF),
    sliderThumbCore = Color(0xFFF0F8FF),
    sliderThumbRing = Color(0xFF8CC8FF),
    sliderThumbGlow = Color(0x527AC0FF),
    dockTop = Color(0xC2131C2E),
    dockBottom = Color(0xCC0A101B),
    dockIndicatorFill = Color(0x1F82C0FF),
    dockIndicatorBorder = Color(0x3D9BCEFF),
    dockIndicatorGlow = Color(0x667AC0FF),
    dockActiveContent = Color(0xFFE4F2FF),
    dockInactiveContent = Color(0xFF8595AB),
)

val LocalQingzhouGlass = staticCompositionLocalOf { LightSunlitGlass }

/**
 * Convenience accessor for the active Day/Night liquid glass tokens inside any Composable.
 */
object QingzhouGlass {
    val tokens: QingzhouGlassTokens
        @Composable get() = LocalQingzhouGlass.current
}

/**
 * Resolves the adaptive in-app Qingzhou brand emblem synchronized with the active
 * Day (晴雪白玉) / Night (月映玄晶) theme — including automatic day-night theme flow.
 */
@DrawableRes
fun qingzhouBrandLogoRes(isDark: Boolean): Int =
    if (isDark) R.drawable.ic_brand_logo_dark else R.drawable.ic_brand_logo_light

/**
 * Applies Qingzhou's signature liquid glass surface:
 * - Translucent vertical gradient fill (snow-porcelain in Light, smoked obsidian in Dark)
 * - Optional Dark-mode top internal radial ambient halo ([accentHalo])
 * - Subtle top hairline specular sheen
 * - Directional 1px refractive border (crisp snow bevel in Light, moonlight-to-plum in Dark)
 */
@Composable
fun Modifier.qingzhouGlassSurface(
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    borderWidth: Dp = 0.85.dp,
    accentHalo: Color? = null,
): Modifier {
    val g = LocalQingzhouGlass.current
    val fillBrush = Brush.verticalGradient(
        colors = if (elevated) listOf(g.elevatedTop, g.elevatedBottom) else listOf(g.cardTop, g.cardBottom),
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(g.rimStart, g.rimMid, g.rimEnd),
    )
    return this
        .clip(shape)
        .background(fillBrush, shape)
        .drawBehind {
            if (g.isDark && accentHalo != null) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentHalo.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.16f),
                        radius = size.maxDimension * 0.68f,
                    ),
                    radius = size.maxDimension * 0.68f,
                    center = Offset(size.width * 0.5f, size.height * 0.16f),
                )
            }
        }
        .drawWithContent {
            drawContent()
            // Top horizontal refractive highlight filament
            val sheenInset = size.width * 0.14f
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, g.topSheen, Color.Transparent),
                    startX = sheenInset,
                    endX = size.width - sheenInset,
                ),
                start = Offset(sheenInset, 0.75.dp.toPx()),
                end = Offset(size.width - sheenInset, 0.75.dp.toPx()),
                strokeWidth = 0.9.dp.toPx(),
            )
        }
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Convenience liquid glass card wrapper replacing opaque Material 3 [Card] containers
 * across Settings, Plugin Center, Transfers, and secondary sheets.
 */
@Composable
fun QingzhouGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    accentHalo: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.qingzhouGlassSurface(
            shape = shape,
            elevated = elevated,
            accentHalo = accentHalo,
        ),
        content = content,
    )
}
