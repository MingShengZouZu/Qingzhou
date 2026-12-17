package com.smbbrowser.app.ui.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.BuildConfig
import com.smbbrowser.app.data.media.PrewarmStatus
import com.smbbrowser.app.data.model.BrowserViewMode
import com.smbbrowser.app.data.plugin.PluginItemState
import com.smbbrowser.app.data.plugin.PluginManager
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.AppSettings
import com.smbbrowser.app.data.storage.MiniPlayerSide
import com.smbbrowser.app.data.storage.ThemeMode
import com.smbbrowser.app.ui.common.AiryCircleBackButton
import com.smbbrowser.app.ui.common.CollapsingLargeTitleHeader
import com.smbbrowser.app.ui.common.FrostedTopBarScaffold
import com.smbbrowser.app.ui.common.LocalReduceMotion
import com.smbbrowser.app.ui.common.QingzhouAnimatedTopSearchBar
import com.smbbrowser.app.ui.common.QingzhouSnackbarHost
import com.smbbrowser.app.ui.common.collapsingTopBarTitle
import com.smbbrowser.app.ui.common.largeTitleCollapseProgress
import com.smbbrowser.app.ui.common.qingzhouBouncePress
import androidx.compose.ui.platform.LocalDensity
import com.smbbrowser.app.ui.plugin.PluginCenterSettingsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.smbbrowser.app.ui.common.QingzhouIcons

private enum class SettingsSubPage(val title: String) {
    ROOT("设置"),
    APPEARANCE("外观与动效"),
    INTERACTION("界面与交互"),
    BROWSING("浏览与后台"),
    STORAGE("存储与索引"),
    PLUGINS("插件中心"),
    ABOUT("关于 轻舟"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit = {},
    onPlumSnowBackdropChange: (Boolean) -> Unit = {},
    onShowHiddenFilesChange: (Boolean) -> Unit = {},
    onDefaultViewModeChange: (BrowserViewMode) -> Unit = {},
    onEnableThumbnailsChange: (Boolean) -> Unit = {},
    onHomeSearchExpandedChange: (Boolean) -> Unit = {},
    onMiniPlayerDefaultSideChange: (MiniPlayerSide) -> Unit = {},
    onFavoriteBackToHomeChange: (Boolean) -> Unit = {},
    onBackgroundKeepAliveChange: (Boolean) -> Unit = {},
    indexedMediaCount: Int = 0,
    prewarmStatus: PrewarmStatus = PrewarmStatus(),
    onTriggerPrewarm: () -> Unit = {},
    onPickDownloadDir: () -> Unit,
    onResetDownloadDir: () -> Unit,
    onCacheCleared: () -> Unit,
    onAutoCheckUpdateChange: (Boolean) -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    availableUpdateVersion: String? = null,
    plugins: List<PluginItemState> = emptyList(),
    pluginManager: PluginManager? = null,
    openPluginCenterTick: Int = 0,
    onSubPageChanged: (Boolean) -> Unit = {},
    externalSearchActive: Boolean = false,
    onSearchActiveChange: (Boolean) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    showRootBackButton: Boolean = true,
    isTabActive: Boolean = true,
    onBack: () -> Unit,
) {
    var currentPage by remember { mutableStateOf(SettingsSubPage.ROOT) }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(externalSearchActive, isTabActive) {
        if (externalSearchActive && isTabActive) {
            delay(260L)
            runCatching { searchFocusRequester.requestFocus() }
        } else if (!externalSearchActive) {
            searchQuery = ""
        }
    }
    LaunchedEffect(currentPage) {
        onSubPageChanged(currentPage != SettingsSubPage.ROOT)
        if (currentPage != SettingsSubPage.ROOT && externalSearchActive) {
            onSearchActiveChange(false)
        }
    }
    DisposableEffect(Unit) {
        onDispose { onSubPageChanged(false) }
    }
    val reduceMotion = LocalReduceMotion.current

    LaunchedEffect(openPluginCenterTick) {
        if (openPluginCenterTick > 0) {
            currentPage = SettingsSubPage.PLUGINS
        }
    }

    BackHandler(enabled = isTabActive && (externalSearchActive || currentPage != SettingsSubPage.ROOT || showRootBackButton)) {
        when {
            externalSearchActive -> {
                searchQuery = ""
                onSearchActiveChange(false)
            }
            currentPage != SettingsSubPage.ROOT -> currentPage = SettingsSubPage.ROOT
            else -> onBack()
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var cacheFileCount by remember { mutableIntStateOf(0) }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshTrigger) {
        delay(260L)
        val stats = withContext(Dispatchers.IO) { computeAppCacheStats(context) }
        cacheFileCount = stats.fileCount
        cacheBytes = stats.totalBytes
    }

    val rootScroll = rememberScrollState()
    val appearanceScroll = rememberScrollState()
    val interactionScroll = rememberScrollState()
    val browsingScroll = rememberScrollState()
    val storageScroll = rememberScrollState()
    val pluginsScroll = rememberScrollState()
    val aboutScroll = rememberScrollState()

    val collapseRangePx = with(LocalDensity.current) { 36.dp.toPx() }
    val rootCollapseProvider = remember(rootScroll, collapseRangePx) {
        { rootScroll.largeTitleCollapseProgress(collapseRangePx) }
    }

    val isScrolled by remember(currentPage) {
        derivedStateOf {
            val active = when (currentPage) {
                SettingsSubPage.ROOT -> rootScroll
                SettingsSubPage.APPEARANCE -> appearanceScroll
                SettingsSubPage.INTERACTION -> interactionScroll
                SettingsSubPage.BROWSING -> browsingScroll
                SettingsSubPage.STORAGE -> storageScroll
                SettingsSubPage.PLUGINS -> pluginsScroll
                SettingsSubPage.ABOUT -> aboutScroll
            }
            active.value > 8
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        FrostedTopBarScaffold(
            isScrolled = isScrolled,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (currentPage != SettingsSubPage.ROOT || showRootBackButton) {
                            AiryCircleBackButton(
                                onClick = {
                                    if (currentPage != SettingsSubPage.ROOT) {
                                        currentPage = SettingsSubPage.ROOT
                                    } else {
                                        onBack()
                                    }
                                },
                            )
                        }
                    },
                    title = {
                        QingzhouAnimatedTopSearchBar(
                            searchActive = currentPage == SettingsSubPage.ROOT && externalSearchActive,
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "搜索设置项（如深色、插件、缓存）...",
                            onClose = {
                                searchQuery = ""
                                onSearchActiveChange(false)
                            },
                            focusRequester = searchFocusRequester,
                            anchorEndInset = 25.dp,
                        ) {
                            Text(
                                text = currentPage.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (currentPage == SettingsSubPage.ROOT) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .padding(start = if (currentPage == SettingsSubPage.ROOT) 0.dp else 6.dp)
                                    .then(
                                        if (currentPage == SettingsSubPage.ROOT) {
                                            Modifier.collapsingTopBarTitle(rootCollapseProvider)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                )
            },
            floatingOverlay = {
                QingzhouSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, bottom = 94.dp),
                )
            },
        ) { topContentPadding ->
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    if (reduceMotion) {
                        ContentTransform(
                            targetContentEnter = fadeIn(tween(110, delayMillis = 40)),
                            initialContentExit = fadeOut(tween(70)),
                            targetContentZIndex = 1f,
                        )
                    } else {
                        val enteringSub = targetState != SettingsSubPage.ROOT
                        if (enteringSub) {
                            ContentTransform(
                                targetContentEnter = slideInHorizontally(tween(200)) { it / 6 } +
                                    fadeIn(tween(150, delayMillis = 45)),
                                initialContentExit = slideOutHorizontally(tween(90)) { -it / 14 } +
                                    fadeOut(tween(75)),
                                targetContentZIndex = 1f,
                            )
                        } else {
                            ContentTransform(
                                targetContentEnter = slideInHorizontally(tween(200)) { -it / 6 } +
                                    fadeIn(tween(150, delayMillis = 45)),
                                initialContentExit = slideOutHorizontally(tween(90)) { it / 14 } +
                                    fadeOut(tween(75)),
                                targetContentZIndex = 1f,
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "settings_subpage",
            ) { page ->
                when (page) {
                    SettingsSubPage.ROOT -> if (externalSearchActive && searchQuery.isNotBlank()) {
                        SettingsSearchResultsList(
                            query = searchQuery.trim(),
                            topPadding = topContentPadding,
                            onSelectPage = { target ->
                                searchQuery = ""
                                onSearchActiveChange(false)
                                currentPage = target
                            },
                        )
                    } else {
                        SettingsCategoryHub(
                            settings = settings,
                            topPadding = topContentPadding,
                            scrollState = rootScroll,
                            collapseProvider = rootCollapseProvider,
                            cacheBytes = cacheBytes,
                            indexedMediaCount = indexedMediaCount,
                            installedPluginCount = plugins.count { it.isInstalled },
                            totalPluginCount = plugins.size,
                            availableUpdateVersion = availableUpdateVersion,
                            onSelectPage = { currentPage = it },
                        )
                    }
                    SettingsSubPage.APPEARANCE -> AppearanceSettingsPage(
                        settings = settings,
                        topPadding = topContentPadding,
                        scrollState = appearanceScroll,
                        onThemeModeChange = onThemeModeChange,
                        onDynamicColorChange = onDynamicColorChange,
                        onReduceMotionChange = onReduceMotionChange,
                        onPlumSnowBackdropChange = onPlumSnowBackdropChange,
                    )
                    SettingsSubPage.INTERACTION -> InteractionSettingsPage(
                        settings = settings,
                        topPadding = topContentPadding,
                        scrollState = interactionScroll,
                        onHomeSearchExpandedChange = onHomeSearchExpandedChange,
                        onFavoriteBackToHomeChange = onFavoriteBackToHomeChange,
                        onMiniPlayerDefaultSideChange = onMiniPlayerDefaultSideChange,
                    )
                    SettingsSubPage.BROWSING -> BrowsingSettingsPage(
                        settings = settings,
                        topPadding = topContentPadding,
                        scrollState = browsingScroll,
                        onShowHiddenFilesChange = onShowHiddenFilesChange,
                        onDefaultViewModeChange = onDefaultViewModeChange,
                        onEnableThumbnailsChange = onEnableThumbnailsChange,
                        onBackgroundKeepAliveChange = onBackgroundKeepAliveChange,
                    )
                    SettingsSubPage.STORAGE -> StorageSettingsPage(
                        settings = settings,
                        topPadding = topContentPadding,
                        scrollState = storageScroll,
                        cacheFileCount = cacheFileCount,
                        cacheBytes = cacheBytes,
                        indexedMediaCount = indexedMediaCount,
                        prewarmStatus = prewarmStatus,
                        onTriggerPrewarm = onTriggerPrewarm,
                        onClearCache = {
                            scope.launch {
                                val freed = withContext(Dispatchers.IO) { clearAppCache(context) }
                                onCacheCleared()
                                refreshTrigger++
                                snackbarHostState.showSnackbar("已清理缓存 ${SmbPathUtils.formatSize(freed)}")
                            }
                        },
                        onPickDownloadDir = onPickDownloadDir,
                        onResetDownloadDir = {
                            onResetDownloadDir()
                            scope.launch { snackbarHostState.showSnackbar("已恢复默认下载目录") }
                        },
                    )
                    SettingsSubPage.PLUGINS -> {
                        if (pluginManager != null) {
                            PluginCenterSettingsPage(
                                plugins = plugins,
                                pluginManager = pluginManager,
                                topPadding = topContentPadding,
                                scrollState = pluginsScroll,
                            )
                        }
                    }
                    SettingsSubPage.ABOUT -> AboutSettingsPage(
                        topPadding = topContentPadding,
                        scrollState = aboutScroll,
                        autoCheckUpdate = settings.autoCheckUpdate,
                        availableUpdateVersion = availableUpdateVersion,
                        onAutoCheckUpdateChange = onAutoCheckUpdateChange,
                        onCheckUpdate = onCheckUpdate,
                        onReplayOnboarding = {
                            currentPage = SettingsSubPage.ROOT
                            onSubPageChanged(false)
                            onReplayOnboarding()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryHub(
    settings: AppSettings,
    topPadding: Dp,
    scrollState: ScrollState,
    collapseProvider: () -> Float,
    cacheBytes: Long,
    indexedMediaCount: Int,
    installedPluginCount: Int,
    totalPluginCount: Int,
    availableUpdateVersion: String?,
    onSelectPage: (SettingsSubPage) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBorder = BorderStroke(
        0.6.dp,
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.50f else 0.62f),
    )
    val cardBg = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.88f else 0.92f)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.42f else 0.52f)

    // Restrained Qingzhou palette: harmonious low-saturation accents matching the airy ink aesthetic
    val primaryAccent = MaterialTheme.colorScheme.primary
    val appearanceAccent = if (isDark) Color(0xFFF4A5B5) else Color(0xFFD6456B)
    val interactionAccent = if (isDark) Color(0xFFE9C46A) else Color(0xFFC27803)
    val browsingAccent = primaryAccent
    val storageAccent = if (isDark) Color(0xFF52C9A2) else Color(0xFF0E8F68)
    val pluginAccent = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4F5BD5)
    val aboutAccent = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D4CC9)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .heightIn(min = maxHeight + 56.dp)
                .padding(start = 16.dp, end = 16.dp, top = topPadding - 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        CollapsingLargeTitleHeader(
            title = "设置",
            collapseProgressProvider = collapseProvider,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = "视觉与操作体验",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(containerColor = cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                SettingsCategoryRow(
                    icon = QingzhouIcons.Palette,
                    accentColor = appearanceAccent,
                    title = "外观与动效",
                    subtitle = buildString {
                        append(if (settings.plumSnowBackdrop) "踏雪寻梅 3D 背景" else "纯净留白背景")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.dynamicColor) {
                            append(" · 动态取色")
                        }
                        if (settings.reduceMotion) {
                            append(" · 减弱动效")
                        }
                    },
                    pillLabel = settings.themeMode.label,
                    onClick = { onSelectPage(SettingsSubPage.APPEARANCE) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = dividerColor,
                )
                SettingsCategoryRow(
                    icon = QingzhouIcons.TouchApp,
                    accentColor = interactionAccent,
                    title = "界面与交互",
                    subtitle = buildString {
                        append(if (settings.homeSearchExpandedByDefault) "搜索默认展开" else "搜索默认折叠")
                        append(" · 音频条${settings.miniPlayerDefaultSide.label}")
                        if (settings.favoriteBackToHome) append(" · 收藏直达首页")
                    },
                    onClick = { onSelectPage(SettingsSubPage.INTERACTION) },
                )
            }
        }

        Text(
            text = "文件、索引与存储",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(containerColor = cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                SettingsCategoryRow(
                    icon = QingzhouIcons.Tune,
                    accentColor = browsingAccent,
                    title = "浏览与后台",
                    subtitle = buildString {
                        append(if (settings.showHiddenFiles) "显示隐藏文件" else "隐藏系统文件")
                        if (settings.backgroundKeepAlive) append(" · 后台保活传输")
                    },
                    pillLabel = if (settings.defaultViewMode == BrowserViewMode.LIST) "列表" else "宫格",
                    onClick = { onSelectPage(SettingsSubPage.BROWSING) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = dividerColor,
                )
                SettingsCategoryRow(
                    icon = QingzhouIcons.Storage,
                    accentColor = storageAccent,
                    title = "存储与索引",
                    subtitle = "已索引 $indexedMediaCount 项 · 缓存 ${SmbPathUtils.formatSize(cacheBytes)}",
                    onClick = { onSelectPage(SettingsSubPage.STORAGE) },
                )
            }
        }

        Text(
            text = "扩展与关于",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(containerColor = cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                SettingsCategoryRow(
                    icon = QingzhouIcons.Extension,
                    accentColor = pluginAccent,
                    title = "插件中心",
                    subtitle = "页内 Office 文档与多格式压缩包扩展",
                    pillLabel = "$installedPluginCount/$totalPluginCount",
                    onClick = { onSelectPage(SettingsSubPage.PLUGINS) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = dividerColor,
                )
                SettingsCategoryRow(
                    icon = QingzhouIcons.Info,
                    accentColor = aboutAccent,
                    title = "关于 轻舟",
                    subtitle = if (availableUpdateVersion != null) {
                        "发现新版本 v$availableUpdateVersion · 点击更新"
                    } else {
                        "检查更新 · SMB2-SMB3.1.1 协议 · 新手引导"
                    },
                    pillLabel = if (availableUpdateVersion != null) "新版本" else "v${BuildConfig.VERSION_NAME}",
                    showBadge = availableUpdateVersion != null,
                    onClick = { onSelectPage(SettingsSubPage.ABOUT) },
                )
            }
        }
    }
    }
}

@Composable
private fun SettingsCategoryRow(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    pillLabel: String? = null,
    showBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val badgeShape = CircleShape
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .qingzhouBouncePress(interaction, pressedScale = 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    accentColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                    badgeShape,
                )
                .border(0.6.dp, accentColor.copy(alpha = if (isDark) 0.28f else 0.20f), badgeShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                if (showBadge) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(Color(0xFFEF4444), CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!pillLabel.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = if (showBadge) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.20f else 0.12f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    0.5.dp,
                    if (showBadge) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    },
                ),
            ) {
                Text(
                    text = pillLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = if (showBadge) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (showBadge) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = QingzhouIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f),
            modifier = Modifier.size(19.dp),
        )
    }
}

private data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val keywords: String,
    val target: SettingsSubPage,
    val icon: ImageVector,
    val accent: Color,
)

@Composable
private fun SettingsSearchResultsList(
    query: String,
    topPadding: Dp,
    onSelectPage: (SettingsSubPage) -> Unit,
) {
    val entries = remember {
        listOf(
            SettingsSearchEntry(
                "深色模式与主题", "外观与动效 · 跟随系统 / 浅色 / 深色",
                "深色 浅色 暗黑 主题 颜色 外观", SettingsSubPage.APPEARANCE, QingzhouIcons.Palette, Color(0xFFEC4899),
            ),
            SettingsSearchEntry(
                "踏雪寻梅 3D 动态背景", "外观与动效 · 水墨梅枝、景深飘雪与陀螺仪视差",
                "梅花 雪 背景 壁纸 3D 陀螺仪 景深 踏雪寻梅", SettingsSubPage.APPEARANCE, QingzhouIcons.Palette, Color(0xFFEC4899),
            ),
            SettingsSearchEntry(
                "动态取色与减弱动效", "外观与动效 · Material You / 低配省电",
                "动态 取色 动效 动画 减弱 流畅", SettingsSubPage.APPEARANCE, QingzhouIcons.Palette, Color(0xFFEC4899),
            ),
            SettingsSearchEntry(
                "首页搜索框默认状态", "界面与交互 · 默认展开或折叠",
                "搜索 首页 展开 折叠", SettingsSubPage.INTERACTION, QingzhouIcons.TouchApp, Color(0xFFF59E0B),
            ),
            SettingsSearchEntry(
                "悬浮音频条停靠方向", "界面与交互 · 靠左 / 靠右贴边",
                "音频 音乐 悬浮 播放条 停靠 左右", SettingsSubPage.INTERACTION, QingzhouIcons.TouchApp, Color(0xFFF59E0B),
            ),
            SettingsSearchEntry(
                "常用目录退出直达首页", "界面与交互 · 收藏快捷返回",
                "收藏 常用目录 返回 首页", SettingsSubPage.INTERACTION, QingzhouIcons.TouchApp, Color(0xFFF59E0B),
            ),
            SettingsSearchEntry(
                "隐藏文件与默认视图", "浏览与后台 · 列表 / 宫格显示",
                "隐藏 文件 视图 列表 宫格 方格", SettingsSubPage.BROWSING, QingzhouIcons.Tune, Color(0xFF3B82F6),
            ),
            SettingsSearchEntry(
                "缩略图与后台保活", "浏览与后台 · 预览加速 / 后台传输",
                "缩略图 预览 后台 保活 传输", SettingsSubPage.BROWSING, QingzhouIcons.Tune, Color(0xFF3B82F6),
            ),
            SettingsSearchEntry(
                "媒体索引与缩略图预热", "存储与索引 · 立即刷新局域网索引",
                "索引 预热 扫描 媒体 图片 视频", SettingsSubPage.STORAGE, QingzhouIcons.Storage, Color(0xFF10B981),
            ),
            SettingsSearchEntry(
                "下载目录与清理缓存", "存储与索引 · 查看占用与清空缓存",
                "下载 目录 缓存 清理 存储 空间", SettingsSubPage.STORAGE, QingzhouIcons.Storage, Color(0xFF10B981),
            ),
            SettingsSearchEntry(
                "插件中心（Office / 压缩包）", "插件中心 · 安装、更新或卸载插件",
                "插件 office word excel ppt 压缩包 zip rar 7z", SettingsSubPage.PLUGINS, QingzhouIcons.Extension, Color(0xFF8B5CF6),
            ),
            SettingsSearchEntry(
                "检查更新、协议与新手引导", "关于 轻舟 · 版本号 / SMB2/3 / 重新引导",
                "更新 版本 关于 协议 smb 引导 开源", SettingsSubPage.ABOUT, QingzhouIcons.Info, Color(0xFF6366F1),
            ),
        )
    }
    val matches = remember(query) {
        entries.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.subtitle.contains(query, ignoreCase = true) ||
                it.keywords.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = topPadding + 6.dp,
                bottom = 118.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (matches.isEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "未找到与“$query”相关的设置项",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            }
        } else {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    matches.forEachIndexed { idx, item ->
                        SettingsCategoryRow(
                            icon = item.icon,
                            accentColor = item.accent,
                            title = item.title,
                            subtitle = item.subtitle,
                            onClick = { onSelectPage(item.target) },
                        )
                        if (idx < matches.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                }
            }
        }
    }
}
