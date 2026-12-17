package com.smbbrowser.app.ui.servers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.DiscoveredHost
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouIcons
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouSpinner
import com.smbbrowser.app.ui.common.QingzhouTextField
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.ui.theme.QingzhouGlassCard
import com.smbbrowser.app.ui.theme.qingzhouGlassSurface
import kotlinx.coroutines.launch
import java.util.UUID

private enum class GuestProbeState {
    PROBING,
    ALLOWED,
    REQUIRES_AUTH,
}

private data class LanFormSeed(
    val displayName: String,
    val portText: String,
    val shareName: String,
    val domain: String,
    val isGuest: Boolean,
    val username: String,
    val password: String,
    val hasSavedAccount: Boolean,
)

private fun seedLanForm(host: DiscoveredHost, existing: SmbServer?): LanFormSeed {
    if (existing == null) {
        return LanFormSeed(
            displayName = host.displayName,
            portText = host.port.toString(),
            shareName = "",
            domain = "",
            isGuest = false,
            username = "",
            password = "",
            hasSavedAccount = false,
        )
    }
    return LanFormSeed(
        displayName = existing.name,
        portText = existing.port.toString(),
        shareName = existing.shareName,
        domain = existing.domain,
        isGuest = existing.isGuest,
        username = existing.username,
        password = existing.password,
        hasSavedAccount = !existing.isGuest && existing.username.isNotBlank(),
    )
}

@Composable
internal fun LanQuickConnectContent(
    host: DiscoveredHost,
    existingServer: SmbServer?,
    onBack: () -> Unit,
    onTestConnection: suspend (SmbServer) -> Result<String>,
    onSaveAndConnect: (server: SmbServer, openImmediately: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val seed = remember(host, existingServer) { seedLanForm(host, existingServer) }

    var displayName by remember(seed) { mutableStateOf(seed.displayName) }
    var portText by remember(seed) { mutableStateOf(seed.portText) }
    var shareName by remember(seed) { mutableStateOf(seed.shareName) }
    var domain by remember(seed) { mutableStateOf(seed.domain) }
    var isGuest by remember(seed) { mutableStateOf(seed.isGuest) }
    var username by remember(seed) { mutableStateOf(seed.username) }
    var password by remember(seed) { mutableStateOf(seed.password) }
    var showPassword by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var userTouchedMode by remember(host) { mutableStateOf(false) }

    var guestProbeState by remember(seed) {
        mutableStateOf(if (seed.hasSavedAccount) GuestProbeState.REQUIRES_AUTH else GuestProbeState.PROBING)
    }
    var guestProbeSummary by remember(host.ip, host.port) { mutableStateOf<String?>(null) }

    var verifying by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var verifyError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(host.ip, host.port, seed.hasSavedAccount) {
        if (seed.hasSavedAccount) return@LaunchedEffect
        guestProbeState = GuestProbeState.PROBING
        val probeTarget = SmbServer(
            name = host.displayName,
            host = host.ip,
            port = host.port,
            shareName = "",
            isGuest = true,
        )
        val result = onTestConnection(probeTarget)
        result.fold(
            onSuccess = { msg ->
                guestProbeState = GuestProbeState.ALLOWED
                guestProbeSummary = msg
                val untouched = !userTouchedMode && username.isBlank() && password.isBlank()
                if (untouched) isGuest = true
            },
            onFailure = {
                guestProbeState = GuestProbeState.REQUIRES_AUTH
            },
        )
    }

    fun buildCandidate(): SmbServer? {
        val validated = buildValidatedLanServer(
            host = host,
            existingServer = existingServer,
            displayName = displayName,
            portText = portText,
            shareName = shareName,
            isGuest = isGuest,
            username = username,
            password = password,
            domain = domain,
        )
        formError = validated.second
        return validated.first
    }

    val guestAlreadyVerified = isGuest &&
        guestProbeState == GuestProbeState.ALLOWED &&
        portText.trim() == host.port.toString() &&
        shareName.isBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LanQuickConnectHeader(
            host = host,
            guestProbeState = guestProbeState,
            onBack = onBack,
        )

        LanLoginModeSwitch(
            isGuest = isGuest,
            onSelectGuest = { nextGuest ->
                userTouchedMode = true
                isGuest = nextGuest
                formError = null
                verifyError = null
            },
        )

        if (!isGuest) {
            LanAccountCredentialsForm(
                username = username,
                onUsernameChange = { username = it; formError = null; verifyError = null },
                password = password,
                onPasswordChange = { password = it; verifyError = null },
                showPassword = showPassword,
                onToggleShowPassword = { showPassword = !showPassword },
            )
        } else {
            LanGuestStatusCard(
                guestProbeState = guestProbeState,
                guestProbeSummary = guestProbeSummary,
            )
        }

        LanAdvancedOptionsSection(
            expanded = showAdvanced,
            onToggle = { showAdvanced = !showAdvanced },
            displayName = displayName,
            onDisplayNameChange = { displayName = it },
            shareName = shareName,
            onShareNameChange = { shareName = it; verifyError = null },
            domain = domain,
            onDomainChange = { domain = it; verifyError = null },
            portText = portText,
            onPortChange = { portText = it.filter(Char::isDigit).take(5); verifyError = null },
            showDomain = !isGuest,
        )

        LanVerificationFeedback(
            formError = formError,
            verifying = verifying,
            verifyError = verifyError,
        )

        LanQuickConnectActions(
            verifying = verifying,
            hasVerifyError = verifyError != null,
            guestAlreadyVerified = guestAlreadyVerified,
            onBack = onBack,
            onSaveAnyway = {
                val candidate = buildCandidate() ?: return@LanQuickConnectActions
                onSaveAndConnect(candidate, false)
            },
            onConnect = {
                val candidate = buildCandidate() ?: return@LanQuickConnectActions
                if (guestAlreadyVerified) {
                    onSaveAndConnect(candidate, true)
                    return@LanQuickConnectActions
                }
                verifying = true
                verifyError = null
                scope.launch {
                    val result = onTestConnection(candidate)
                    verifying = false
                    result.fold(
                        onSuccess = { onSaveAndConnect(candidate, true) },
                        onFailure = { err ->
                            verifyError = err.localizedMessage ?: "连接失败，请核对用户名和密码"
                        },
                    )
                }
            },
        )

        Spacer(Modifier.height(14.dp))
    }
}

@Suppress("LongParameterList")
private fun buildValidatedLanServer(
    host: DiscoveredHost,
    existingServer: SmbServer?,
    displayName: String,
    portText: String,
    shareName: String,
    isGuest: Boolean,
    username: String,
    password: String,
    domain: String,
): Pair<SmbServer?, String?> {
    val port = portText.trim().toIntOrNull()
    if (port == null || port !in 1..65535) {
        return null to "端口需在 1 ~ 65535 之间"
    }
    if (!isGuest && username.isBlank()) {
        return null to "请输入用户名，或切换为访客免密"
    }
    val cleanShare = shareName.trim().trim('/', '\\')
    val resolvedName = displayName.trim().ifEmpty { host.displayName }
    val server = SmbServer(
        id = existingServer?.id ?: UUID.randomUUID().toString(),
        name = resolvedName,
        host = host.ip,
        port = port,
        shareName = cleanShare,
        isGuest = isGuest,
        username = if (isGuest) "" else username.trim(),
        password = if (isGuest) "" else password,
        domain = if (isGuest) "" else domain.trim(),
        lastConnectedAt = existingServer?.lastConnectedAt ?: 0L,
    )
    return server to null
}

@Suppress("LongParameterList")
@Composable
private fun LanAccountCredentialsForm(
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    showPassword: Boolean,
    onToggleShowPassword: () -> Unit,
) {
    QingzhouTextField(
        value = username,
        onValueChange = onUsernameChange,
        label = "用户名",
        placeholder = "系统用户名或微软账号邮箱",
        modifier = Modifier.fillMaxWidth(),
    )
    QingzhouTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = "密码",
        placeholder = "系统登录密码（非开机 PIN）",
        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            QingzhouIconButton(onClick = onToggleShowPassword) {
                Icon(
                    imageVector = if (showPassword) QingzhouIcons.VisibilityOff else QingzhouIcons.Visibility,
                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    LanCredentialTipsCard()
}

@Composable
private fun LanVerificationFeedback(
    formError: String?,
    verifying: Boolean,
    verifyError: String?,
) {
    formError?.let { err ->
        Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }

    if (verifying) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QingzhouSpinner(size = 15.dp, strokeWidth = 2.dp)
            Text(
                text = "正在验证账号与共享权限…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    verifyError?.let { err ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = QingzhouIcons.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun LanQuickConnectActions(
    verifying: Boolean,
    hasVerifyError: Boolean,
    guestAlreadyVerified: Boolean,
    onBack: () -> Unit,
    onSaveAnyway: () -> Unit,
    onConnect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasVerifyError) {
            QingzhouGhostButton(
                text = "仍要保存",
                enabled = !verifying,
                onClick = onSaveAnyway,
            )
        } else {
            QingzhouTonalButton(
                text = "返回列表",
                enabled = !verifying,
                onClick = onBack,
            )
        }
        QingzhouPrimaryButton(
            text = if (guestAlreadyVerified) "保存并进入" else "验证并进入",
            enabled = !verifying,
            onClick = onConnect,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LanQuickConnectHeader(
    host: DiscoveredHost,
    guestProbeState: GuestProbeState,
    onBack: () -> Unit,
) {
    val g = LocalQingzhouGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QingzhouIconButton(
            onClick = onBack,
            size = 36.dp,
        ) {
            Icon(
                imageVector = QingzhouIcons.ArrowBack,
                contentDescription = "返回列表",
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "连接 ${host.displayName}",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${host.ip}:${host.port}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LanProbeStatusBadge(guestProbeState = guestProbeState, isDark = g.isDark)
            }
        }
    }
}

@Composable
private fun LanProbeStatusBadge(
    guestProbeState: GuestProbeState,
    isDark: Boolean,
) {
    val (bg, fg, label) = when (guestProbeState) {
        GuestProbeState.PROBING -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            "检测免密",
        )
        GuestProbeState.ALLOWED -> Triple(
            if (isDark) Color(0x2834D399) else Color(0x1E059669),
            if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
            "支持访客免密",
        )
        GuestProbeState.REQUIRES_AUTH -> Triple(
            if (isDark) Color(0x2660A5FA) else Color(0x181E4266),
            if (isDark) Color(0xFF93C5FD) else Color(0xFF1E4266),
            "需要账号密码",
        )
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (guestProbeState == GuestProbeState.PROBING) {
            QingzhouSpinner(size = 10.dp, strokeWidth = 1.5.dp, color = fg)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun LanLoginModeSwitch(
    isGuest: Boolean,
    onSelectGuest: (Boolean) -> Unit,
) {
    val g = LocalQingzhouGlass.current
    val trackShape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .qingzhouGlassSurface(shape = trackShape, borderWidth = 0.75.dp)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(false to "账号密码", true to "访客免密").forEach { (guestOption, label) ->
            val selected = isGuest == guestOption
            val segShape = RoundedCornerShape(10.dp)
            val fillBrush = if (selected) {
                Brush.verticalGradient(listOf(g.primaryBtnTop, g.primaryBtnBottom))
            } else {
                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(segShape)
                    .background(fillBrush, segShape)
                    .then(
                        if (selected && g.isDark) {
                            Modifier.border(0.75.dp, g.primaryBtnBorder, segShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelectGuest(guestOption) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) g.primaryBtnContent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LanCredentialTipsCard() {
    QingzhouGlassCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = QingzhouIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "登录凭据核对",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            TipLine(
                lead = "Windows 微软账号",
                detail = "填完整邮箱 + 微软账号密码，勿填开机 4 位 PIN",
            )
            TipLine(
                lead = "本地账号 / macOS / NAS",
                detail = "填对应的系统登录用户名与密码",
            )
            TipLine(
                lead = "不确定用户名",
                detail = "在电脑命令行运行 whoami，取 \\ 后面的名称",
            )
        }
    }
}

@Composable
private fun TipLine(
    lead: String,
    detail: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(4.5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
        )
        Text(
            text = "$lead：$detail",
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LanGuestStatusCard(
    guestProbeState: GuestProbeState,
    guestProbeSummary: String?,
) {
    val g = LocalQingzhouGlass.current
    val allowed = guestProbeState == GuestProbeState.ALLOWED
    val accent = if (allowed) {
        if (g.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    QingzhouGlassCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (allowed) QingzhouIcons.CheckCircle else QingzhouIcons.Info,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (allowed && guestProbeSummary != null) {
                    guestProbeSummary
                } else {
                    "若设备未开启匿名共享，将无法免密进入，可切换为账号密码登录。"
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = if (allowed) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun LanAdvancedOptionsSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    shareName: String,
    onShareNameChange: (String) -> Unit,
    domain: String,
    onDomainChange: (String) -> Unit,
    portText: String,
    onPortChange: (String) -> Unit,
    showDomain: Boolean,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "lan_advanced_chevron",
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "更多选项（名称、默认共享、端口）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = QingzhouIcons.ChevronDown,
                contentDescription = if (expanded) "收起更多选项" else "展开更多选项",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QingzhouTextField(
                        value = displayName,
                        onValueChange = onDisplayNameChange,
                        label = "显示名称",
                        modifier = Modifier.weight(2.2f),
                    )
                    QingzhouTextField(
                        value = portText,
                        onValueChange = onPortChange,
                        label = "端口",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                QingzhouTextField(
                    value = shareName,
                    onValueChange = onShareNameChange,
                    label = "默认共享目录（可选）",
                    placeholder = "留空列出全部共享",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showDomain) {
                    QingzhouTextField(
                        value = domain,
                        onValueChange = onDomainChange,
                        label = "域 / 工作组（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
