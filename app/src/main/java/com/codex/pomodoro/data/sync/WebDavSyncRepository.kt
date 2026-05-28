package com.codex.pomodoro.data.sync

import com.codex.pomodoro.data.PomodoroRepository
import com.codex.pomodoro.data.backup.BackupCategory
import com.codex.pomodoro.data.backup.BackupMeta
import com.codex.pomodoro.data.backup.BackupPayload
import com.codex.pomodoro.data.backup.BackupRecord
import com.codex.pomodoro.data.db.CategoryEntity
import com.codex.pomodoro.data.db.TimerRecordEntity
import com.codex.pomodoro.data.preferences.PreferencesManager
import com.codex.pomodoro.data.preferences.WebDavConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeFormatter

data class SyncResult(
    val categories: Int,
    val records: Int,
    val newCategories: Int = 0,
    val newRecords: Int = 0,
    val merged: Boolean = false,
)

class WebDavSyncRepository(
    private val repository: PomodoroRepository,
    private val preferencesManager: PreferencesManager,
    private val client: OkHttpClient = OkHttpClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun uploadOverwrite(): SyncResult {
        val config = requireConfig()
        val localData = exportLocalData()
        pushData(config, encodeWebDavData(localData))
        preferencesManager.markSynced()

        return SyncResult(
            categories = localData.categories.size,
            records = localData.records.size,
        )
    }

    suspend fun downloadOverwrite(): SyncResult {
        val config = requireConfig()
        val remoteData = fetchRemoteData(config) ?: error("云端暂无备份文件")
        val remoteCategoryIds = remoteData.categories.mapNotNull { it.id }.toSet()
        repository.replaceAll(
            categories = remoteData.categories.map { it.toEntity() },
            records = remoteData.records
                .filter { it.categoryId in remoteCategoryIds }
                .map { it.toEntity() },
            markAsMutated = false,
        )
        preferencesManager.markSynced()
        return SyncResult(
            categories = remoteData.categories.size,
            records = remoteData.records.count { it.categoryId in remoteCategoryIds },
        )
    }

    suspend fun smartMerge(): SyncResult {
        val config = requireConfig()
        val localData = exportLocalData()
        val remoteData = fetchRemoteData(config)

        if (remoteData == null) {
            pushData(config, encodeWebDavData(localData))
            preferencesManager.markSynced()
            return SyncResult(
                categories = localData.categories.size,
                records = localData.records.size,
                merged = false,
            )
        }

        val localCategories = repository.getAllCategories()
        val localCategoryIndex = localCategories.associateBy { categoryKey(it, localCategories) }
        val idMap = mutableMapOf<Long, Long>()
        var newCategoryCount = 0

        val remoteParents = remoteData.categories.filter { it.parentId == null }
        val remoteChildren = remoteData.categories.filter { it.parentId != null }

        remoteParents.forEach { remoteCategory ->
            val remoteId = remoteCategory.id ?: return@forEach
            val key = categoryKey(remoteCategory, remoteData.categories)
            val localMatch = localCategoryIndex[key]
            if (localMatch != null) {
                idMap[remoteId] = localMatch.id
            } else {
                idMap[remoteId] = repository.addCategory(
                    name = remoteCategory.name,
                    color = remoteCategory.color,
                    parentId = null,
                )
                newCategoryCount += 1
            }
        }

        remoteChildren.forEach { remoteCategory ->
            val remoteId = remoteCategory.id ?: return@forEach
            val mappedParentId = remoteCategory.parentId?.let { idMap[it] } ?: return@forEach
            val key = categoryKey(remoteCategory, remoteData.categories)
            val localMatch = localCategoryIndex[key]
            if (localMatch != null) {
                idMap[remoteId] = localMatch.id
            } else {
                idMap[remoteId] = repository.addCategory(
                    name = remoteCategory.name,
                    color = remoteCategory.color,
                    parentId = mappedParentId,
                )
                newCategoryCount += 1
            }
        }

        val localRecordKeys = repository.getAllRecords()
            .map { recordKey(it.categoryId, it.date, it.startTime, it.duration) }
            .toMutableSet()
        var newRecordCount = 0

        val localCategoryIds = repository.getAllCategories().map { it.id }.toSet()
        remoteData.records.forEach { remoteRecord ->
            val mappedCategoryId = idMap[remoteRecord.categoryId]
                ?: remoteRecord.categoryId.takeIf { it in localCategoryIds }
                ?: return@forEach
            val key = recordKey(
                categoryId = mappedCategoryId,
                date = remoteRecord.date,
                startTime = remoteRecord.startTime,
                duration = remoteRecord.duration,
            )
            if (localRecordKeys.add(key)) {
                repository.addRecord(
                    TimerRecordEntity(
                        categoryId = mappedCategoryId,
                        date = remoteRecord.date,
                        startTime = remoteRecord.startTime,
                        duration = remoteRecord.duration,
                    ),
                )
                newRecordCount += 1
            }
        }

        val mergedData = exportLocalData()
        pushData(config, encodeWebDavData(mergedData))
        preferencesManager.markSynced()

        return SyncResult(
            categories = mergedData.categories.size,
            records = mergedData.records.size,
            newCategories = newCategoryCount,
            newRecords = newRecordCount,
            merged = true,
        )
    }

    suspend fun testConnection(config: WebDavConfig): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(config.url)
            .method("OPTIONS", null)
            .applyAuth(config)
            .build()

        client.newCall(request).execute().use { response ->
            response.isSuccessful || response.code == 405 || response.code == 401
        }
    }

    private suspend fun requireConfig(): WebDavConfig =
        preferencesManager.webDavConfig.first() ?: error("未配置 WebDAV 服务器")

    private suspend fun exportLocalData(): BackupPayload {
        val categories = repository.getAllCategories()
        val records = repository.getAllRecords()
        return BackupPayload(
            meta = BackupMeta(
                exportedAt = DateTimeFormatter.ISO_INSTANT.format(Instant.now()),
                appVersion = "1.0-native",
                categoryCount = categories.size,
                recordCount = records.size,
            ),
            categories = categories.map {
                BackupCategory(
                    id = it.id,
                    name = it.name,
                    color = it.color,
                    parentId = it.parentId,
                    createdAt = it.createdAt,
                    sortOrder = it.sortOrder,
                    archived = it.archived,
                )
            },
            records = records.map {
                BackupRecord(
                    id = it.id,
                    categoryId = it.categoryId,
                    date = it.date,
                    startTime = it.startTime,
                    duration = it.duration,
                )
            },
        )
    }

    private suspend fun fetchRemoteData(config: WebDavConfig): BackupPayload? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${config.url}/pomodoro-backup.json")
            .get()
            .applyAuth(config)
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) throw IOException("获取云端数据失败：HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            json.decodeFromString<BackupPayload>(body)
        }
    }

    private suspend fun pushData(config: WebDavConfig, rawJson: String) = withContext(Dispatchers.IO) {
        val body = rawJson.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("${config.url}/pomodoro-backup.json")
            .put(body)
            .applyAuth(config)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("上传失败：HTTP ${response.code}")
        }
    }

    private fun encodeWebDavData(payload: BackupPayload): String =
        json.encodeToString(payload.toWebDavPayload())

    private fun BackupPayload.toWebDavPayload(): WebDavPayload =
        WebDavPayload(
            meta = meta,
            categories = categories.map {
                WebDavCategory(
                    id = it.id,
                    name = it.name,
                    color = it.color,
                    parentId = it.parentId,
                    archived = if (it.archived) 1 else 0,
                    createdAt = it.createdAt ?: System.currentTimeMillis(),
                    sortOrder = it.sortOrder ?: it.createdAt ?: System.currentTimeMillis(),
                )
            },
            records = records,
        )

    private fun Request.Builder.applyAuth(config: WebDavConfig): Request.Builder {
        if (config.username.isNotBlank() || config.password.isNotBlank()) {
            header("Authorization", Credentials.basic(config.username, config.password))
        }
        return this
    }

    private fun BackupCategory.toEntity(): CategoryEntity =
        CategoryEntity(
            id = id ?: 0,
            name = name,
            color = color,
            parentId = parentId,
            archived = archived,
            createdAt = createdAt ?: System.currentTimeMillis(),
            sortOrder = sortOrder ?: createdAt ?: System.currentTimeMillis(),
        )

    private fun BackupRecord.toEntity(): TimerRecordEntity =
        TimerRecordEntity(
            id = id ?: 0,
            categoryId = categoryId,
            date = date,
            startTime = startTime,
            duration = duration,
        )

    private fun categoryKey(category: CategoryEntity, allCategories: List<CategoryEntity>): String {
        if (category.parentId == null) return "root/${category.name}"
        val parent = allCategories.firstOrNull { it.id == category.parentId }
        return "${parent?.name ?: "unknown"}/${category.name}"
    }

    private fun categoryKey(category: BackupCategory, allCategories: List<BackupCategory>): String {
        if (category.parentId == null) return "root/${category.name}"
        val parent = allCategories.firstOrNull { it.id == category.parentId }
        return "${parent?.name ?: "unknown"}/${category.name}"
    }

    private fun recordKey(
        categoryId: Long,
        date: String,
        startTime: Long,
        duration: Int,
    ): String = "$categoryId|$date|$startTime|$duration"
}

@Serializable
private data class WebDavPayload(
    val meta: BackupMeta = BackupMeta(),
    val categories: List<WebDavCategory> = emptyList(),
    val records: List<BackupRecord> = emptyList(),
)

@Serializable
private data class WebDavCategory(
    val id: Long? = null,
    val name: String,
    val color: String,
    val parentId: Long? = null,
    val archived: Int = 0,
    @SerialName("created_at")
    val createdAt: Long,
    @SerialName("sort_order")
    val sortOrder: Long,
)
