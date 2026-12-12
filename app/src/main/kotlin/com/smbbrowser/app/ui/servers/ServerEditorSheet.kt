package com.smbbrowser.app.ui.servers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouSwitch
import com.smbbrowser.app.ui.common.QingzhouTextField
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerEditorSheet(
    initialServer: SmbServer?,
    onDismiss: () -> Unit,
    onTestConnection: suspend (SmbServer) -> Result<String>,
    onSave: (SmbServer) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var name by remember(initialServer) { mutableStateOf(initialServer?.name ?: "") }
    var host by remember(initialServer) { mutableStateOf(initialServer?.host ?: "") }
    var portText by remember(initialServer) { mutableStateOf((initialServer?.port ?: 445).toString()) }
    var shareName by remember(initialServer) { mutableStateOf(initialServer?.shareName ?: "") }
    var isGuest by remember(initialServer) { mutableStateOf(initialServer?.isGuest ?: false) }
    var username by remember(initialServer) { mutableStateOf(initialServer?.username ?: "") }
    var password by remember(initialServer) { mutableStateOf(initialServer?.password ?: "") }
    var domain by remember(initialServer) { mutableStateOf(initialServer?.domain ?: "") }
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
        return SmbServer(
            id = initialServer?.id ?: java.util.UUID.randomUUID().toString(),
            name = displayName,
            host = cleanHost,
            port = port,
            shareName = cleanShare,
            isGuest = isGuest,
            username = if (isGuest) "" else username.trim(),
            password = if (isGuest) "" else password,
            domain = if (isGuest) "" else domain.trim(),
            lastConnectedAt = initialServer?.lastConnectedAt ?: 0L,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (initialServer == null) "添加 SMB 服务器" else "编辑 SMB 服务器",
                style = MaterialTheme.typography.headlineMedium,
            )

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
                    onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                    label = "端口",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }

            QingzhouTextField(
                value = shareName,
                onValueChange = { shareName = it; testMessage = null },
                label = "默认共享名（可选）",
                placeholder = "留空自动列出全部共享",
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "访客模式",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    QingzhouSwitch(checked = isGuest, onCheckedChange = { isGuest = it; testMessage = null })
                }
            }

            AnimatedVisibility(visible = !isGuest) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    QingzhouTextField(
                        value = username,
                        onValueChange = { username = it; testMessage = null },
                        label = "用户名 *",
                        placeholder = "如 Administrator、邮箱 或 域\\用户名",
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
                        onValueChange = { domain = it },
                        label = "域 / 工作组（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            formError?.let { err ->
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            testMessage?.let { (ok, msg) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (ok) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (ok) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QingzhouTonalButton(
                    text = if (testing) "测试中..." else "测试连接",
                    onClick = {
                        val candidate = buildCandidate() ?: return@QingzhouTonalButton
                        testing = true
                        testMessage = null
                        scope.launch {
                            val res = onTestConnection(candidate)
                            testing = false
                            testMessage = res.fold(
                                onSuccess = { true to it },
                                onFailure = { false to (it.localizedMessage ?: "连接失败，请检查地址与凭证") },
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
                    enabled = !testing,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
