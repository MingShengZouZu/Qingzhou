package com.smbbrowser.app.ui.media

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.ui.common.QingzhouDropdownDivider
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.QingzhouDangerButton
import com.smbbrowser.app.ui.common.QingzhouDialog
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

private const val MAX_TEXT_PREVIEW_BYTES = 4 * 1024 * 1024

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextViewerScreen(
    server: SmbServer,
    item: SmbFileItem,
    smbClient: SmbClientManager,
    onDownload: () -> Unit,
    onOpenExternal: () -> Unit = {},
    onSavedToRemote: () -> Unit = {},
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var originalContent by remember { mutableStateOf<String?>(null) }
    var editedContent by remember { mutableStateOf("") }
    var detectedCharset by remember { mutableStateOf<Charset>(StandardCharsets.UTF_8) }
    var isEditing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var fontSizeSp by remember { mutableFloatStateOf(14f) }
    var useMonospace by remember(item.path) { mutableStateOf(item.category == FileCategory.CODE) }

    val hasUnsavedChanges = originalContent != null && editedContent != originalContent

    val handleExit: () -> Unit = {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onClose()
        }
    }

    BackHandler(onBack = handleExit)

    LaunchedEffect(server.id, server.shareName, item.path, reloadNonce) {
        isLoading = true
        errorMessage = null
        val res = smbClient.readFileBytes(server, item.path, maxBytes = MAX_TEXT_PREVIEW_BYTES)
        res.onSuccess { bytes ->
            val (decoded, charset) = decodeTextSmart(bytes)
            detectedCharset = charset
            originalContent = decoded
            editedContent = decoded
            isLoading = false
        }.onFailure { err ->
            errorMessage = err.localizedMessage ?: "读取文本失败"
            isLoading = false
        }
    }

    val saveChanges: () -> Unit = {
        if (!isSaving && originalContent != null) {
            scope.launch {
                isSaving = true
                val parentDir = SmbPathUtils.parentOf(item.path)
                val payload = editedContent.toByteArray(detectedCharset)
                val result = smbClient.uploadFromStream(
                    server = server,
                    remoteDirPath = parentDir,
                    fileName = item.name,
                    inputStream = ByteArrayInputStream(payload),
                    onProgress = {},
                )
                isSaving = false
                result.onSuccess {
                    originalContent = editedContent
                    onSavedToRemote()
                    snackbarHostState.showSnackbar(
                        message = "已保存到服务器",
                        duration = SnackbarDuration.Short,
                    )
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(
                        message = err.localizedMessage ?: "保存失败，请检查写入权限",
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { com.smbbrowser.app.ui.common.QingzhouSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = handleExit) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "关闭")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (hasUnsavedChanges) "${item.name} *" else item.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val lineCount = remember(editedContent) {
                            if (editedContent.isEmpty()) 0 else editedContent.count { it == '\n' } + 1
                        }
                        val sub = if (originalContent != null) {
                            val modeLabel = if (isEditing) "编辑中" else "长按可选词"
                            "$lineCount 行 · $modeLabel"
                        } else {
                            SmbPathUtils.formatSize(item.size)
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    if (originalContent != null) {
                        if (isEditing && hasUnsavedChanges) {
                            IconButton(
                                onClick = saveChanges,
                                enabled = !isSaving,
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Save,
                                        contentDescription = "保存到服务器",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { isEditing = !isEditing }) {
                            Icon(
                                imageVector = if (isEditing) Icons.Rounded.Visibility else Icons.Rounded.Edit,
                                contentDescription = if (isEditing) "切换到阅读模式" else "编辑文本",
                                tint = if (isEditing) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { moreMenuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "更多选项")
                        }
                        QingzhouDropdownMenu(
                            expanded = moreMenuExpanded,
                            onDismissRequest = { moreMenuExpanded = false },
                        ) {
                            QingzhouDropdownItem(
                                text = "增大字号 (${fontSizeSp.toInt()}sp)",
                                leadingIcon = Icons.Rounded.TextIncrease,
                                onClick = {
                                    fontSizeSp = (fontSizeSp + 2f).coerceAtMost(24f)
                                },
                            )
                            QingzhouDropdownItem(
                                text = "减小字号",
                                leadingIcon = Icons.Rounded.TextDecrease,
                                onClick = {
                                    fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(11f)
                                },
                            )
                            QingzhouDropdownItem(
                                text = "等宽字体",
                                leadingIcon = Icons.Rounded.Code,
                                selected = useMonospace,
                                onClick = {
                                    useMonospace = !useMonospace
                                    moreMenuExpanded = false
                                },
                            )
                            QingzhouDropdownDivider()
                            if (originalContent != null) {
                                QingzhouDropdownItem(
                                    text = "复制全文",
                                    leadingIcon = Icons.Rounded.ContentCopy,
                                    onClick = {
                                        moreMenuExpanded = false
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText(item.name, editedContent))
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = "已复制全文",
                                                duration = SnackbarDuration.Short,
                                            )
                                        }
                                    },
                                )
                            }
                            QingzhouDropdownItem(
                                text = "用其他应用打开",
                                leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenExternal()
                                },
                            )
                            QingzhouDropdownItem(
                                text = "下载到本地",
                                leadingIcon = Icons.Rounded.Download,
                                onClick = {
                                    moreMenuExpanded = false
                                    onDownload()
                                },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                if (zoomChange != 1f) {
                                    fontSizeSp = (fontSizeSp * zoomChange).coerceIn(10f, 28f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "正在加载文本内容...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { reloadNonce++ }) {
                            Text("重试")
                        }
                    }
                }
                originalContent != null -> {
                    val textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.55f).sp,
                        fontFamily = if (useMonospace) FontFamily.Monospace else FontFamily.Default,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    if (isEditing) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            BasicTextField(
                                value = editedContent,
                                onValueChange = { editedContent = it },
                                textStyle = textStyle,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            SelectionContainer {
                                Text(
                                    text = editedContent,
                                    style = textStyle,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        QingzhouDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "有未保存的修改",
            actions = {
                QingzhouDangerButton(
                    text = "放弃修改",
                    onClick = {
                        showDiscardDialog = false
                        onClose()
                    },
                )
                QingzhouPrimaryButton(
                    text = "保存",
                    onClick = {
                        showDiscardDialog = false
                        saveChanges()
                    },
                )
            },
        ) {
            Text(
                text = "是否将修改保存到服务器，或直接放弃？",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun decodeTextSmart(bytes: ByteArray): Pair<String, Charset> {
    if (bytes.size >= 2) {
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        if (b0 == 0xFF && b1 == 0xFE) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE) to StandardCharsets.UTF_16LE
        }
        if (b0 == 0xFE && b1 == 0xFF) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE) to StandardCharsets.UTF_16BE
        }
    }
    if (bytes.size >= 3) {
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        if (b0 == 0xEF && b1 == 0xBB && b2 == 0xBF) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8) to StandardCharsets.UTF_8
        }
    }
    return String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF") to StandardCharsets.UTF_8
}
