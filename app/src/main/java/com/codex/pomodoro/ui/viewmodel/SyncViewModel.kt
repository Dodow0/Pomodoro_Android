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

data class SyncUiState(
    val hasUnsyncedChanges: Boolean = false,
    val lifeUpEnabled: Boolean = false,
    val webDavConfig: WebDavConfig? = null,
    val exportedJson: String = "",
    val exportedCsv: String = "",
    val message: String = "",
    val isBusy: Boolean = false,
    val pendingLifeUpCount: Int = 0,
)

class SyncViewModel(
    private val preferencesManager: PreferencesManager,
    private val transferRepository: JsonTransferRepository,
    private val webDavSyncRepository: WebDavSyncRepository,
    private val lifeUpIntegration: LifeUpIntegration,
) : ViewModel() {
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
            setMessage("WebDAV 配置已保存")
        }
    }

    fun exportJson(onExported: (String) -> Unit = {}) {
        runBusy("JSON 已导出") {
            val raw = transferRepository.exportAsJson()
            localState.value = localState.value.copy(exportedJson = raw, exportedCsv = "")
            onExported(raw)
        }
    }

    fun exportCsv(onExported: (String) -> Unit = {}) {
        runBusy("CSV 已导出") {
            val raw = transferRepository.exportAsCsv()
            localState.value = localState.value.copy(exportedCsv = raw, exportedJson = "")
            onExported(raw)
        }
    }

    fun importJson(rawJson: String) {
        runBusy("JSON 导入完成") {
            val result = transferRepository.importFromJson(rawJson)
            setMessage("导入 ${result.categoryCount} 个分类，${result.recordCount} 条记录")
        }
    }

    fun uploadOverwrite() {
        runBusy("上传覆盖完成") {
            val result = webDavSyncRepository.uploadOverwrite()
            setMessage("已上传 ${result.categories} 个分类，${result.records} 条记录")
        }
    }

    fun downloadOverwrite() {
        runBusy("拉取覆盖完成") {
            val result = webDavSyncRepository.downloadOverwrite()
            setMessage("已拉取 ${result.categories} 个分类，${result.records} 条记录")
        }
    }

    fun smartMerge() {
        runBusy("智能合并完成") {
            val result = webDavSyncRepository.smartMerge()
            setMessage("新增 ${result.newCategories} 个分类，${result.newRecords} 条记录")
        }
    }

    fun syncPendingLifeUp() {
        runBusy("LifeUp 待同步已处理") {
            val pendingSyncs = preferencesManager.pendingLifeUpSyncs.first()
            var syncedCount = 0
            for (pendingSync in pendingSyncs) {
                val result = lifeUpIntegration.syncPendingPomodoroToLifeUp(pendingSync)
                if (!result.triggered) {
                    setMessage("已同步 ${syncedCount} 条，剩余待稍后重试")
                    return@runBusy
                }
                syncedCount += 1
            }
            setMessage("已同步 ${syncedCount} 条 LifeUp 记录")
        }
    }

    fun showMessage(message: String) {
        setMessage(message)
    }

    private fun runBusy(
        successMessage: String,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            localState.value = localState.value.copy(isBusy = true, message = "")
            try {
                block()
                if (localState.value.message.isBlank()) {
                    setMessage(successMessage)
                }
            } catch (error: Exception) {
                setMessage(error.message ?: "操作失败")
            } finally {
                localState.value = localState.value.copy(isBusy = false)
            }
        }
    }

    private fun setMessage(message: String) {
        localState.value = localState.value.copy(message = message)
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
