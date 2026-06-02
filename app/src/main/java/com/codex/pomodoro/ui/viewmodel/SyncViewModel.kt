package com.codex.pomodoro.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.data.LifeUpIntegration
import com.codex.pomodoro.data.backup.JsonTransferRepository
import com.codex.pomodoro.data.preferences.PreferencesManager
import com.codex.pomodoro.data.preferences.WebDavConfig
import com.codex.pomodoro.data.sync.WebDavSyncRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SyncMessageType {
    Success,
    Error,
}

data class SyncMessage(
    val text: String,
    val type: SyncMessageType,
    val id: Long,
)

data class SyncUiState(
    val hasUnsyncedChanges: Boolean = false,
    val lifeUpEnabled: Boolean = false,
    val webDavConfig: WebDavConfig? = null,
    val exportedJson: String = "",
    val exportedCsv: String = "",
    val message: SyncMessage? = null,
    val isBusy: Boolean = false,
    val pendingLifeUpCount: Int = 0,
)

class SyncViewModel(
    private val preferencesManager: PreferencesManager,
    private val transferRepository: JsonTransferRepository,
    private val webDavSyncRepository: WebDavSyncRepository,
    private val lifeUpIntegration: LifeUpIntegration,
) : ViewModel() {
    private var nextMessageId = 0L
    private val localState = kotlinx.coroutines.flow.MutableStateFlow(
        SyncUiState(),
    )

    val uiState: StateFlow<SyncUiState> = combine(
        preferencesManager.hasUnsyncedChanges,
        preferencesManager.lifeUpSyncEnabled,
        preferencesManager.webDavConfig,
        preferencesManager.pendingLifeUpSyncs,
        localState,
    ) { hasUnsyncedChanges, lifeUpEnabled, config, pendingLifeUpSyncs, local ->
        local.copy(
            hasUnsyncedChanges = hasUnsyncedChanges,
            lifeUpEnabled = lifeUpEnabled,
            webDavConfig = config,
            pendingLifeUpCount = pendingLifeUpSyncs.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncUiState())

    fun setLifeUpEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setLifeUpSyncEnabled(enabled)
        }
    }

    fun saveWebDavConfig(url: String, username: String, password: String) {
        viewModelScope.launch {
            preferencesManager.saveWebDavConfig(
                WebDavConfig(
                    url = url,
                    username = username,
                    password = password,
                ),
            )
            setMessage("WebDAV 配置已保存", SyncMessageType.Success)
        }
    }

    fun exportJson(onExported: (String) -> Unit = {}) {
        runBusy(successMessage = null) {
            val raw = transferRepository.exportAsJson()
            localState.value = localState.value.copy(exportedJson = raw, exportedCsv = "")
            onExported(raw)
        }
    }

    fun exportCsv(onExported: (String) -> Unit = {}) {
        runBusy(successMessage = null) {
            val raw = transferRepository.exportAsCsv()
            localState.value = localState.value.copy(exportedCsv = raw, exportedJson = "")
            onExported(raw)
        }
    }

    fun importJson(rawJson: String) {
        runBusy("JSON 导入完成") {
            val result = transferRepository.importFromJson(rawJson)
            setMessage("导入 ${result.categoryCount} 个分类，${result.recordCount} 条记录", SyncMessageType.Success)
        }
    }

    fun uploadOverwrite() {
        runBusy("上传覆盖完成") {
            val result = webDavSyncRepository.uploadOverwrite()
            setMessage("已上传 ${result.categories} 个分类，${result.records} 条记录", SyncMessageType.Success)
        }
    }

    fun downloadOverwrite() {
        runBusy("拉取覆盖完成") {
            val result = webDavSyncRepository.downloadOverwrite()
            setMessage("已拉取 ${result.categories} 个分类，${result.records} 条记录", SyncMessageType.Success)
        }
    }

    fun smartMerge() {
        runBusy("智能合并完成") {
            val result = webDavSyncRepository.smartMerge()
            setMessage("新增 ${result.newCategories} 个分类，${result.newRecords} 条记录", SyncMessageType.Success)
        }
    }

    fun syncPendingLifeUp() {
        runBusy("LifeUp 待同步已处理") {
            val pendingSyncs = preferencesManager.pendingLifeUpSyncs.first()
            var syncedCount = 0
            for (pendingSync in pendingSyncs) {
                val result = lifeUpIntegration.syncPendingPomodoroToLifeUp(pendingSync)
                if (!result.triggered) {
                    setMessage("已同步 ${syncedCount} 条，剩余待稍后重试", SyncMessageType.Success)
                    return@runBusy
                }
                syncedCount += 1
            }
            setMessage("已同步 ${syncedCount} 条 LifeUp 记录", SyncMessageType.Success)
        }
    }

    fun showMessage(message: String, type: SyncMessageType = SyncMessageType.Error) {
        setMessage(message, type)
    }

    fun clearMessage(messageId: Long) {
        val currentMessage = localState.value.message ?: return
        if (currentMessage.id == messageId) {
            localState.value = localState.value.copy(message = null)
        }
    }

    private fun runBusy(
        successMessage: String?,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            localState.value = localState.value.copy(isBusy = true, message = null)
            try {
                block()
                if (successMessage != null && localState.value.message == null) {
                    setMessage(successMessage, SyncMessageType.Success)
                }
            } catch (error: Exception) {
                setMessage(error.message ?: "操作失败", SyncMessageType.Error)
            } finally {
                localState.value = localState.value.copy(isBusy = false)
            }
        }
    }

    private fun setMessage(message: String, type: SyncMessageType) {
        localState.value = localState.value.copy(
            message = SyncMessage(
                text = message,
                type = type,
                id = ++nextMessageId,
            ),
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SyncViewModel(
                        preferencesManager = container.preferencesManager,
                        transferRepository = container.jsonTransferRepository,
                        webDavSyncRepository = container.webDavSyncRepository,
                        lifeUpIntegration = container.lifeUpIntegration,
                    ) as T
                }
            }
    }
}
