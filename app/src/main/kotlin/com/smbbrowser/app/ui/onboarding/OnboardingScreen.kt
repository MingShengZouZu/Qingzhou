package com.smbbrowser.app.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smbbrowser.app.R
import com.smbbrowser.app.ui.common.LocalReduceMotion
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.qingzhouDialogEnter
import kotlinx.coroutines.launch

private enum class OnboardingStageType {
    BRAND_COVER,
    SMB_CONNECT,
    INTERACTION,
    MODULAR_PREVIEW,
}

private data class OnboardingSlide(
    val stageType: OnboardingStageType,
    val accentLight: Color,
    val accentDark: Color,
    val tag: String,
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
)

private val ONBOARDING_SLIDES = listOf(
    OnboardingSlide(
        stageType = OnboardingStageType.BRAND_COVER,
        accentLight = Color(0xFF2563EB),
        accentDark = Color(0xFF60A5FA),
        tag = "东方玉瓷 · 克制灵动",
        title = "轻舟",
        subtitle = "以玉瓷通透与踏雪寻梅为意境，雕琢无压迫感的交互秩序；轻如一叶扁舟，让局域网文件与影音如本地般直达。",
        highlights = listOf("玉瓷美学", "全自主交互", "轻盈直达"),
    ),
    OnboardingSlide(
        stageType = OnboardingStageType.SMB_CONNECT,
        accentLight = Color(0xFF059669),
        accentDark = Color(0xFF34D399),
        tag = "SMB2-SMB3.1.1",
        title = "局域网高速直连",
        subtitle = "自动发现电脑与 NAS，实时协商协议版本，点开即览共享目录。",
        highlights = listOf("雷达发现", "协议检测", "手风琴编辑"),
    ),
    OnboardingSlide(
        stageType = OnboardingStageType.INTERACTION,
        accentLight = Color(0xFF2563EB),
        accentDark = Color(0xFF60A5FA),
        tag = "轻舟交互语言",
        title = "灵动岛与悬浮 Dock",
        subtitle = "顶栏胶囊随页变形、三页语境秒搜，长按底部 Dock 横滑流转。",
        highlights = listOf("三页秒搜", "长按切页", "踏雪寻梅"),
    ),
    OnboardingSlide(
        stageType = OnboardingStageType.MODULAR_PREVIEW,
        accentLight = Color(0xFF7C3AED),
        accentDark = Color(0xFFA78BFA),
        tag = "全能预览 · 插件拓展",
        title = "图影音文档一站直达",
        subtitle = "内置图影音与字幕歌词，插件中心按需安装 Office 与压缩包。",
        highlights = listOf("Office 预览", "多格式压缩", "断点续传"),
    ),
)

@Composable
fun OnboardingDialog(
    onFinish: () -> Unit,
) {
    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        OnboardingScreen(
            onFinish = onFinish,
            modifier = Modifier
                .qingzhouDialogEnter()
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .widthIn(max = 384.dp),
        )
    }
}

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val reduceMotion = LocalReduceMotion.current
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_SLIDES.size })
    val scope = rememberCoroutineScope()
    val currentSlide = ONBOARDING_SLIDES[pagerState.currentPage]
    val isFirstPage = pagerState.currentPage == 0
    val isLastPage = pagerState.currentPage == ONBOARDING_SLIDES.lastIndex

    val stageAccent by animateColorAsState(
        targetValue = if (isDark) currentSlide.accentDark else currentSlide.accentLight,
        animationSpec = tween(320),
        label = "onboard_stage_accent",
    )

    val cardShape = RoundedCornerShape(32.dp)
    val cardBg = if (isDark) Color(0xFF141922) else Color(0xFFFAFBFD)

    Surface(
        shape = cardShape,
        color = cardBg,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFF0F172A).copy(alpha = 0.08f),
        ),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle atmospheric porcelain glow that shifts with the active slide accent
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                stageAccent.copy(alpha = if (isDark) 0.18f else 0.13f),
                                Color.Transparent,
                            ),
                            center = Offset(520f, 180f),
                            radius = 700f,
                        ),
                    ),
            )

            // Whisper-soft top-left plum blossom silhouette tying onboarding to Qingzhou's visual identity
            Image(
                painter = painterResource(
                    id = if (isDark) R.drawable.bg_plum_tl_dark else R.drawable.bg_plum_tl_light,
                ),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(134.dp)
                    .offset(x = (-14).dp, y = (-10).dp)
                    .alpha(if (isDark) 0.26f else 0.32f),
            )

            // Subtle bottom-right plum whisper for balanced composition
            Image(
                painter = painterResource(
                    id = if (isDark) R.drawable.bg_plum_br_dark else R.drawable.bg_plum_br_light,
                ),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(106.dp)
                    .offset(x = 14.dp, y = 12.dp)
                    .alpha(if (isDark) 0.14f else 0.18f),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Minimalist top bar: step badge on left + close icon on right (no duplicate brand header)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.05f),
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${ONBOARDING_SLIDES.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    QingzhouIconButton(
                        onClick = onFinish,
                        size = 32.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭引导",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Locked-height 4-slide showcase (zero vertical jumping across slides)
                HorizontalPager(
                    state = pagerState,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(354.dp),
                ) { page ->
                    val slide = ONBOARDING_SLIDES[page]
                    val accent = if (isDark) slide.accentDark else slide.accentLight
                    val isCover = slide.stageType == OnboardingStageType.BRAND_COVER
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Bespoke hero visual stage
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(172.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            accent.copy(alpha = if (isDark) 0.14f else 0.09f),
                                            if (isDark) Color(0xFF1A2230).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.74f),
                                        ),
                                    ),
                                )
                                .border(
                                    width = 0.7.dp,
                                    color = accent.copy(alpha = if (isDark) 0.24f else 0.18f),
                                    shape = RoundedCornerShape(24.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (slide.stageType) {
                                OnboardingStageType.BRAND_COVER -> BrandCoverMiniStage(
                                    accent = accent,
                                    isDark = isDark,
                                    reduceMotion = reduceMotion,
                                )
                                OnboardingStageType.SMB_CONNECT -> SmbConnectMiniStage(
                                    accent = accent,
                                    isDark = isDark,
                                    reduceMotion = reduceMotion,
                                )
                                OnboardingStageType.INTERACTION -> InteractionMiniStage(
                                    accent = accent,
                                    isDark = isDark,
                                    reduceMotion = reduceMotion,
                                )
                                OnboardingStageType.MODULAR_PREVIEW -> ModularPreviewMiniStage(
                                    accent = accent,
                                    isDark = isDark,
                                    reduceMotion = reduceMotion,
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = slide.tag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }

                        Spacer(Modifier.height(9.dp))

                        Text(
                            text = slide.title,
                            style = if (isCover) {
                                MaterialTheme.typography.headlineSmall
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(7.dp))

                        Text(
                            text = slide.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            minLines = 3,
                            maxLines = 3,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            slide.highlights.forEach { label ->
                                Surface(
                                    shape = CircleShape,
                                    color = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.045f),
                                    border = BorderStroke(
                                        0.5.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                    ),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Expanding pill page indicator synced with slide accent
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(ONBOARDING_SLIDES.size) { index ->
                        val selected = pagerState.currentPage == index
                        val pillWidth by animateDpAsState(
                            targetValue = if (selected) 24.dp else 6.dp,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                            label = "onboard_dot_w_$index",
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (selected) stageAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            animationSpec = tween(200),
                            label = "onboard_dot_c_$index",
                        )
                        Box(
                            modifier = Modifier
                                .size(width = pillWidth, height = 6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                },
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Fixed-geometry action bar (zero horizontal button shift)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QingzhouGhostButton(
                        text = if (isFirstPage) "跳过" else "上一步",
                        onClick = {
                            if (isFirstPage) {
                                onFinish()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        height = 44.dp,
                        modifier = Modifier.width(68.dp),
                    )
                    QingzhouPrimaryButton(
                        text = if (isLastPage) "开启轻舟之旅" else "下一步",
                        onClick = {
                            if (isLastPage) {
                                onFinish()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        },
                        trailingIcon = if (!isLastPage) Icons.AutoMirrored.Rounded.ArrowForward else null,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Slide 1 hero stage: Centered Qingzhou emblem with serene breathing porcelain halo + v2.0 mark.
 */
@Composable
private fun BrandCoverMiniStage(
    accent: Color,
    isDark: Boolean,
    reduceMotion: Boolean,
) {
    val breathe = if (reduceMotion) {
        0.5f
    } else {
        val infinite = rememberInfiniteTransition(label = "brand_breathe")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "brand_breathe_p",
        ).value
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.44f)
            drawCircle(
                color = accent.copy(alpha = 0.11f + 0.06f * breathe),
                radius = 52.dp.toPx() + 6.dp.toPx() * breathe,
                center = center,
            )
            drawCircle(
                color = accent.copy(alpha = 0.22f),
                radius = 66.dp.toPx() + 5.dp.toPx() * breathe,
                center = center,
                style = Stroke(width = 1.6f),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isDark) Color(0xFF1F2735) else Color.White,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        val s = 1f + 0.025f * breathe
                        scaleX = s
                        scaleY = s
                    },
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_logo),
                        contentDescription = "轻舟图标",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isDark) Color(0xFF1F2735).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.88f),
                border = BorderStroke(0.6.dp, accent.copy(alpha = 0.22f)),
            ) {
                Text(
                    text = "Qingzhou · v2.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/**
 * Slide 2 mini-stage: Pulsing LAN discovery rings + authentic miniature Qingzhou SMB 3 device card.
 */
@Composable
private fun SmbConnectMiniStage(
    accent: Color,
    isDark: Boolean,
    reduceMotion: Boolean,
) {
    val pulse = if (reduceMotion) {
        0.45f
    } else {
        val infinite = rememberInfiniteTransition(label = "smb_radar")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "smb_radar_p",
        ).value
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxR = size.minDimension * 0.62f
            listOf(pulse, (pulse + 0.5f) % 1f).forEach { phase ->
                drawCircle(
                    color = accent.copy(alpha = (1f - phase) * 0.24f),
                    radius = 28f + phase * maxR,
                    center = center,
                    style = Stroke(width = 2.2f),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isDark) Color(0xFF1F2735) else Color.White,
            border = BorderStroke(0.7.dp, accent.copy(alpha = 0.28f)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Home-NAS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "SMB 3",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "192.168.1.10 · 已就绪",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }
    }
}

/**
 * Slide 3 mini-stage: Miniature Dynamic Island pill + gliding floating jade-glass Dock.
 */
@Composable
private fun InteractionMiniStage(
    accent: Color,
    isDark: Boolean,
    reduceMotion: Boolean,
) {
    val activeSlotFloat = if (reduceMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "dock_demo")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dock_demo_pos",
        ).value
    }

    val surfaceBg = if (isDark) Color(0xFF1F2735) else Color.White
    val borderCol = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.08f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "轻舟",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            )
            Surface(
                shape = CircleShape,
                color = surfaceBg,
                border = BorderStroke(0.7.dp, borderCol),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = surfaceBg.copy(alpha = 0.94f),
            border = BorderStroke(0.7.dp, borderCol),
            shadowElevation = 3.dp,
            modifier = Modifier
                .width(216.dp)
                .height(48.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = (69f * activeSlotFloat).dp)
                        .size(width = 68.dp, height = 40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (isDark) 0.24f else 0.14f)),
                )
                val icons = listOf(Icons.Rounded.Home, Icons.Rounded.Dns, Icons.Rounded.Settings)
                val labels = listOf("首页", "设备", "设置")
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    icons.forEachIndexed { idx, icon ->
                        val isNear = kotlin.math.abs(activeSlotFloat - idx) < 0.5f
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(68.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isNear) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = labels[idx],
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (isNear) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isNear) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Slide 4 mini-stage: 4-tile media mosaic + floating modular plugin badges.
 */
@Composable
private fun ModularPreviewMiniStage(
    accent: Color,
    isDark: Boolean,
    reduceMotion: Boolean,
) {
    val floatY = if (reduceMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "mod_float")
        infinite.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mod_float_y",
        ).value
    }

    val tileBg = if (isDark) Color(0xFF1F2735) else Color.White
    val mediaItems: List<Triple<ImageVector, String, Color>> = listOf(
        Triple(Icons.Rounded.Image, "图片", if (isDark) Color(0xFF34D399) else Color(0xFF059669)),
        Triple(Icons.Rounded.PlayCircle, "视频", if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)),
        Triple(Icons.Rounded.Description, "文档", if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)),
        Triple(Icons.Rounded.MusicNote, "音频", if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            mediaItems.forEachIndexed { idx, (icon, label, tint) ->
                val phaseOffset = if (idx % 2 == 0) floatY else -floatY
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tileBg,
                    border = BorderStroke(0.6.dp, tint.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { translationY = phaseOffset },
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniPluginBadge(
                icon = Icons.Rounded.Extension,
                label = "Office 办公插件",
                tint = accent,
                bg = tileBg,
            )
            MiniPluginBadge(
                icon = Icons.Rounded.FolderZip,
                label = "多格式压缩插件",
                tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                bg = tileBg,
            )
        }
    }
}

@Composable
private fun MiniPluginBadge(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
) {
    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(0.6.dp, tint.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
