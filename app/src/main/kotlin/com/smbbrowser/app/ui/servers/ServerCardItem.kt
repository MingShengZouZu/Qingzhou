package com.smbbrowser.app.ui.servers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.smb.SmbProtocolStatus
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouSwitch
import com.smbbrowser.app.ui.common.QingzhouTextField
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.app.ui.common.qingzhouBouncePress
import com.smbbrowser.app.ui.common.LocalReduceMotion
import kotlinx.coroutines.launch

@Composable
internal fun ServerCard(
    server: SmbServer,
    protocolStatus: SmbProtocolStatus? = null,
    isDragging: Boolean = false,
    isExpanded: Boolean = false,
    showDragHandle: Boolean = false,
    onStartDrag: () -> Unit = {},
    onDragDelta: (Float) -> Unit = {},
    onEndDrag: () -> Unit = {},
    onClick: () -> Unit,
    onToggleExpand: () -> Unit = {},
    onProtocolClick: () -> Unit = {},
    onTestConnection: suspend (SmbServer) -> Result<String> = { Result.success("连接正常") },
    onSave: (SmbServer) -> Unit = {},
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOnline = protocolStatus?.isOnline
    val headerInteraction = remember { MutableInteractionSource() }
    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "server_expand_arrow_${server.id}",
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = when {
                isDragging -> 1.2.dp
                isExpanded -> 1.dp
                else -> 0.6.dp
            },
            color = when {
                isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                isExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            },
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!isExpanded) Modifier.qingzhouBouncePress(headerInteraction, pressedScale = 0.96f) else Modifier,
            )
            .then(
                if (showDragHandle && !isExpanded) {
                    Modifier.pointerInput(server.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { onStartDrag() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.y)
                            },
                            onDragEnd = { onEndDrag() },
                            onDragCancel = { onEndDrag() },
                        )
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = headerInteraction,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick,
                )
                .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val deviceAccent = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
            val iconShape = RoundedCornerShape(15.dp)
            Box(modifier = Modifier.size(48.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    deviceAccent.copy(alpha = 0.24f),
                                    deviceAccent.copy(alpha = 0.09f),
                                ),
                            ),
                            iconShape,
                        )
                        .border(0.6.dp, deviceAccent.copy(alpha = 0.24f), iconShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = deviceAccent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                if (isOnline != null) {
                    val reduceMotion = LocalReduceMotion.current
                    if (isOnline && !reduceMotion) {
                        val pulse = rememberInfiniteTransition(label = "online_halo_${server.id}")
                        val haloScale by pulse.animateFloat(
                            initialValue = 0.88f,
                            targetValue = 1.26f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(1300),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "online_halo_scale_${server.id}",
                        )
                        val haloAlpha by pulse.animateFloat(
                            initialValue = 0.42f,
                            targetValue = 0.14f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(1300),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "online_halo_alpha_${server.id}",
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer {
                                        scaleX = haloScale
                                        scaleY = haloScale
                                        alpha = haloAlpha
                                    }
                                    .background(Color(0xFF10B981), CircleShape),
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(Color(0xFF10B981), CircleShape)
                                    .border(1.5.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(
                                        if (isOnline) Color(0xFF10B981) else MaterialTheme.colorScheme.outline,
                                        CircleShape,
                                    )
                                    .border(1.5.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 1200,
                                velocity = 36.dp,
                            ),
                    )
                    when (protocolStatus) {
                        is SmbProtocolStatus.Supported -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onProtocolClick),
                            ) {
                                Text(
                                    text = protocolStatus.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        is SmbProtocolStatus.Unsupported -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onProtocolClick),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "不支持",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "查看协议详情",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                        }
                        else -> Unit
                    }
                }
                Spacer(Modifier.height(4.dp))
                val subtitle = if (server.lastConnectedAt > 0L) {
                    "最近访问 ${SmbPathUtils.formatRecentTimestamp(server.lastConnectedAt)}"
                } else {
                    "尚未访问"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (showDragHandle) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .pointerInput(server.id) {
                            detectDragGestures(
                                onDragStart = { onStartDrag() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onDragDelta(dragAmount.y)
                                },
                                onDragEnd = { onEndDrag() },
                                onDragCancel = { onEndDrag() },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = "拖动排序",
                        tint = if (isDragging) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
                        },
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            IconButton(onClick = onToggleExpand) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "收起编辑" else "展开编辑",
                    tint = if (isExpanded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.graphicsLayer { rotationZ = arrowRotation },
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 480f),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(150)),
            exit = shrinkVertically(
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 540f),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(110)),
        ) {
            InlineServerEditor(
                server = server,
                onTestConnection = onTestConnection,
                onSave = onSave,
                onDelete = onDelete,
            )
        }
        }
    }
}

@Composable
private fun InlineServerEditor(
    server: SmbServer,
    onTestConnection: suspend (SmbServer) -> Result<String>,
    onSave: (SmbServer) -> Unit,
    onDelete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(server) { mutableStateOf(server.name) }
    var host by remember(server) { mutableStateOf(server.host) }
    var portText by remember(server) { mutableStateOf(server.port.toString()) }
    var shareName by remember(server) { mutableStateOf(server.shareName) }
    var isGuest by remember(server) { mutableStateOf(server.isGuest) }
    var username by remember(server) { mutableStateOf(server.username) }
    var password by remember(server) { mutableStateOf(server.password) }
    var domain by remember(server) { mutableStateOf(server.domain) }
    var showPassword by remember { mutableStateOf(false) }

    var testing by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    fun buildCandidate(): SmbServer? {
        val cleanHost = host.trim()
        val cleanShare = shareName.trim().trim('/', '\\')
        val port = portText.trim().toIntOrNull()
        if (cleanHost.isEmpty()) {
            formError = "请输入服务器 IP 或主机名"
            return null
        }
        if (port == null || port !in 1..65535) {
            formError = "端口必须在 1 ~ 65535 之间"
            return null
        }
        if (!isGuest && username.isBlank()) {
            formError = "非访客模式请输入用户名"
            return null
        }
        formError = null
        val displayName = name.trim().ifEmpty {
            if (cleanShare.isNotEmpty()) "$cleanHost / $cleanShare" else cleanHost
        }
        return server.copy(
            name = displayName,
            host = cleanHost,
            port = port,
            shareName = cleanShare,
            isGuest = isGuest,
            username = if (isGuest) "" else username.trim(),
            password = if (isGuest) "" else password,
            domain = if (isGuest) "" else domain.trim(),
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QingzhouTextField(
                value = name,
                onValueChange = { name = it },
                label = "显示名称（可选）",
                placeholder = "例如：客厅 NAS / 书房电脑",
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QingzhouTextField(
                    value = host,
                    onValueChange = { host = it; testMessage = null },
                    label = "主机 / IP *",
                    placeholder = "192.168.1.100",
                    modifier = Modifier.weight(2.2f),
                )
                QingzhouTextField(
                    value = portText,
                    onValueChange = { portText = it.filter(Char::isDigit).take(5); testMessage = null },
                    label = "端口",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }

            QingzhouTextField(
                value = shareName,
                onValueChange = { shareName = it; testMessage = null },
                label = "默认共享目录（可选）",
                placeholder = "留空自动列出全部共享",
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "访客模式（匿名连接）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    QingzhouSwitch(
                        checked = isGuest,
                        onCheckedChange = {
                            isGuest = it
                            formError = null
                            testMessage = null
                        },
                    )
                }
            }

            AnimatedVisibility(visible = !isGuest) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QingzhouTextField(
                        value = username,
                        onValueChange = { username = it; testMessage = null },
                        label = "用户名 *",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    QingzhouTextField(
                        value = password,
                        onValueChange = { password = it; testMessage = null },
                        label = "密码",
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    QingzhouTextField(
                        value = domain,
                        onValueChange = { domain = it; testMessage = null },
                        label = "域 / 工作组（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            formError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            testMessage?.let { (ok, msg) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (ok) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QingzhouIconButton(
                    onClick = onDelete,
                    size = 44.dp,
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.error,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除设备",
                        modifier = Modifier.size(20.dp),
                    )
                }

                QingzhouTonalButton(
                    text = if (testing) "测试中..." else "测试连接",
                    onClick = {
                        val candidate = buildCandidate() ?: return@QingzhouTonalButton
                        testing = true
                        testMessage = null
                        scope.launch {
                            val result = onTestConnection(candidate)
                            testing = false
                            testMessage = result.fold(
                                onSuccess = { true to it },
                                onFailure = { false to (it.message ?: "连接失败") },
                            )
                        }
                    },
                    enabled = !testing,
                    modifier = Modifier.weight(1f),
                )

                QingzhouPrimaryButton(
                    text = "保存",
                    onClick = {
                        val candidate = buildCandidate() ?: return@QingzhouPrimaryButton
                        onSave(candidate)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
