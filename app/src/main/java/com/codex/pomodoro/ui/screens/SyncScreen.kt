package com.codex.pomodoro.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.R
import com.codex.pomodoro.ui.components.PwaButton
import com.codex.pomodoro.ui.components.PwaCard
import com.codex.pomodoro.ui.components.PwaModal
import com.codex.pomodoro.ui.components.PwaPageHeader
import com.codex.pomodoro.ui.components.PwaSwitch
import com.codex.pomodoro.ui.theme.PomodoroColors
import com.codex.pomodoro.ui.theme.PomodoroMotion
import com.codex.pomodoro.ui.theme.PomodoroSpacing
import com.codex.pomodoro.ui.viewmodel.SyncViewModel
import java.io.OutputStreamWriter

@Composable
fun SyncScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val viewModel: SyncViewModel = viewModel(factory = SyncViewModel.factory(container))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var url by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var pendingJsonExport by remember { mutableStateOf<String?>(null) }
    var pendingCsvExport by remember { mutableStateOf<String?>(null) }
    var webDavExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingWebDavAction by remember { mutableStateOf<WebDavOverwriteAction?>(null) }
    val context = LocalContext.current
    val contentResolver = context.contentResolver

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            contentResolver.openInputStream(uri)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
        }.onSuccess { rawJson ->
            viewModel.importJson(rawJson)
        }.onFailure {
            viewModel.showMessage(it.message ?: "读取 JSON 文件失败")
        }
    }
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val rawJson = pendingJsonExport ?: return@rememberLauncherForActivityResult
        pendingJsonExport = null
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)
                ?.use { stream ->
                    OutputStreamWriter(stream, Charsets.UTF_8).use { writer ->
                        writer.write(rawJson)
                    }
                }
        }.onSuccess {
            viewModel.showMessage("JSON 已保存")
        }.onFailure {
            viewModel.showMessage(it.message ?: "保存 JSON 文件失败")
        }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        val rawCsv = pendingCsvExport ?: return@rememberLauncherForActivityResult
        pendingCsvExport = null
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)
                ?.use { stream ->
                    OutputStreamWriter(stream, Charsets.UTF_8).use { writer ->
                        writer.write(rawCsv)
                    }
                }
        }.onSuccess {
            viewModel.showMessage("CSV 已保存")
        }.onFailure {
            viewModel.showMessage(it.message ?: "保存 CSV 文件失败")
        }
    }

    LaunchedEffect(state.webDavConfig) {
        state.webDavConfig?.let {
            url = it.url
            username = it.username
            password = it.password
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val headerEyebrow = when {
                state.pendingLifeUpCount > 0 -> "LifeUp 有待同步记录"
                state.hasUnsyncedChanges -> "本地有未同步改动"
                else -> "本地数据已同步"
            }
        PwaPageHeader(
            eyebrow = headerEyebrow,
            title = "同步与数据",
            eyebrowColor = if (headerEyebrow == "本地有未同步改动") {
                PomodoroColors.Danger
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(PomodoroSpacing.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(PomodoroSpacing.SectionGap),
        ) {
            PwaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("LifeUp 同步", style = MaterialTheme.typography.titleMedium)
                        Text("计时结束后写入 LifeUp", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PwaSwitch(checked = state.lifeUpEnabled, onCheckedChange = viewModel::setLifeUpEnabled)
                }
                if (state.pendingLifeUpCount > 0) {
                    Text(
                        "${state.pendingLifeUpCount} 条 LifeUp 记录待同步",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PwaButton(
                        text = "同步到 LifeUp",
                        enabled = !state.isBusy && state.lifeUpEnabled,
                        onClick = viewModel::syncPendingLifeUp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!state.lifeUpEnabled) {
                        Text(
                            "开启 LifeUp 同步后可补发这些记录",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            PwaCard {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { webDavExpanded = !webDavExpanded },
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("WebDAV", style = MaterialTheme.typography.titleMedium)
                            Text("远端备份与恢复", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_lucide_chevron_right),
                            contentDescription = if (webDavExpanded) "折叠 WebDAV" else "展开 WebDAV",
                            modifier = Modifier.rotate(if (webDavExpanded) 90f else 0f),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AnimatedVisibility(
                        visible = webDavExpanded,
                        enter = expandVertically(animationSpec = tween(PomodoroMotion.Normal)) +
                            fadeIn(animationSpec = tween(PomodoroMotion.Fast)),
                        exit = shrinkVertically(animationSpec = tween(PomodoroMotion.Normal)) +
                            fadeOut(animationSpec = tween(PomodoroMotion.Fast)),
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            OutlinedTextField(
                                value = url,
                                onValueChange = { url = it },
                                label = { Text("服务器地址") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("用户名") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("密码 / 应用密码") },
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    Icon(
                                        painter = painterResource(
                                            if (passwordVisible) {
                                                R.drawable.ic_lucide_eye_off
                                            } else {
                                                R.drawable.ic_lucide_eye
                                            },
                                        ),
                                        contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                        modifier = Modifier
                                            .clickable { passwordVisible = !passwordVisible }
                                            .padding(8.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            PwaButton(
                                text = "保存配置",
                                enabled = !state.isBusy,
                                onClick = { viewModel.saveWebDavConfig(url, username, password) },
                                modifier = Modifier.fillMaxWidth(),
                                primary = false,
                            )
                            PwaButton(
                                text = "智能合并",
                                enabled = !state.isBusy,
                                onClick = viewModel::smartMerge,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PwaButton(
                                    text = "上传备份",
                                    enabled = !state.isBusy,
                                    onClick = { pendingWebDavAction = WebDavOverwriteAction.Upload },
                                    modifier = Modifier.weight(1f),
                                    primary = false,
                                )
                                PwaButton(
                                    text = "下载恢复",
                                    enabled = !state.isBusy,
                                    onClick = { pendingWebDavAction = WebDavOverwriteAction.Download },
                                    modifier = Modifier.weight(1f),
                                    primary = false,
                                )
                            }
                        }
                    }
                }
            }

            PwaCard {
                Text("导入导出", style = MaterialTheme.typography.titleMedium)
                PwaButton(
                    text = "导入 JSON",
                    enabled = !state.isBusy,
                    onClick = {
                        importJsonLauncher.launch(
                            arrayOf("application/json", "text/*", "application/octet-stream"),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PwaButton(
                        text = "导出 JSON",
                        enabled = !state.isBusy,
                        onClick = {
                            viewModel.exportJson { rawJson ->
                                pendingJsonExport = rawJson
                                exportJsonLauncher.launch("pomodoro-backup.json")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        primary = false,
                    )
                    PwaButton(
                        text = "导出 CSV",
                        enabled = !state.isBusy,
                        onClick = {
                            viewModel.exportCsv { rawCsv ->
                                pendingCsvExport = rawCsv
                                exportCsvLauncher.launch("pomodoro-records.csv")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        primary = false,
                    )
                }
            }

            if (state.isBusy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Text("处理中", modifier = Modifier.padding(start = 12.dp))
                }
            }
            if (state.message.isNotBlank()) {
                Text(state.message, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }

    pendingWebDavAction?.let { action ->
        WebDavOverwriteDialog(
            action = action,
            onDismiss = { pendingWebDavAction = null },
            onConfirm = {
                pendingWebDavAction = null
                when (action) {
                    WebDavOverwriteAction.Upload -> viewModel.uploadOverwrite()
                    WebDavOverwriteAction.Download -> viewModel.downloadOverwrite()
                }
            },
        )
    }
}

@Composable
private fun WebDavOverwriteDialog(
    action: WebDavOverwriteAction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val isUpload = action == WebDavOverwriteAction.Upload
    PwaModal(onDismiss = onDismiss, width = 300.dp, verticalSpacing = 8.dp) {
        Text(
            if (isUpload) "覆盖远端备份？" else "覆盖本机数据？",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            if (isUpload) {
                "上传备份会用当前本机数据覆盖 WebDAV 上的备份文件。"
            } else {
                "下载恢复会用 WebDAV 备份覆盖本机分类和记录，请确认当前本机数据已妥善备份。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PwaButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f), primary = false)
            PwaButton("继续", onClick = onConfirm, modifier = Modifier.weight(1f))
        }
    }
}

private enum class WebDavOverwriteAction {
    Upload,
    Download,
}
