package com.codex.pomodoro.data.backup

import com.codex.pomodoro.data.PomodoroRepository
import com.codex.pomodoro.data.db.CategoryEntity
import com.codex.pomodoro.data.db.TimerRecordEntity
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class JsonTransferRepository(
    private val repository: PomodoroRepository,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun exportAsJson(): String {
        val categories = repository.getActiveCategories()
        val records = repository.getAllRecords()
        val payload = BackupPayload(
            meta = BackupMeta(
                exportedAt = DateTimeFormatter.ISO_INSTANT.format(Instant.now()),
                appVersion = "1.0",
                categoryCount = categories.size,
                recordCount = records.size,
            ),
            categories = categories.map { category ->
                BackupCategory(
                    id = category.id,
                    name = category.name,
                    color = category.color,
                    parentId = category.parentId,
                    createdAt = category.createdAt,
                    sortOrder = category.sortOrder,
                    archived = category.archived,
                )
            },
            records = records.map { record ->
                BackupRecord(
                    id = record.id,
                    categoryId = record.categoryId,
                    date = record.date,
                    startTime = record.startTime,
                    duration = record.duration,
                )
            },
        )
        return json.encodeToString(payload)
    }

    suspend fun exportAsCsv(): String {
        val categories = repository.getAllCategories().associateBy { it.id }
        val records = repository.getAllRecords()
        val rows = mutableListOf("日期,开始时间,时长(分钟),大类,小类")

        records.forEach { record ->
            val category = categories[record.categoryId]
            val parent = category?.parentId?.let { categories[it] }
            val parentName = parent?.name ?: category?.name.orEmpty()
            val childName = if (parent == null) "" else category?.name.orEmpty()
            val startText = timeFormatter.format(Instant.ofEpochMilli(record.startTime))
            val minutes = kotlin.math.round(record.duration / 60.0).toInt()
            rows += listOf(
                record.date,
                startText,
                minutes.toString(),
                parentName,
                childName,
            ).joinToString(",") { csvEscape(it) }
        }

        return rows.joinToString("\n")
    }

    suspend fun importFromJson(rawJson: String): ImportResult {
        val backup = json.decodeFromString<BackupPayload>(rawJson)
        val existingCategories = repository.getAllCategories()
        val existingRecords = repository.getAllRecords()
        val idMap = mutableMapOf<Long, Long>()
        var importedCategories = 0
        var importedRecords = 0

        val parents = backup.categories.filter { it.parentId == null }
        val children = backup.categories.filter { it.parentId != null }

        parents.forEach { category ->
            val oldId = category.id ?: return@forEach
            val match = existingCategories.firstOrNull {
                it.name == category.name && it.parentId == null
            }
            if (match != null) {
                idMap[oldId] = match.id
            } else {
                idMap[oldId] = repository.addCategory(
                    name = category.name,
                    color = category.color,
                    parentId = null,
                )
                importedCategories += 1
            }
        }

        children.forEach { category ->
            val oldId = category.id ?: return@forEach
            val newParentId = category.parentId?.let { idMap[it] } ?: return@forEach
            val match = existingCategories.firstOrNull {
                it.name == category.name && it.parentId == newParentId
            }
            if (match != null) {
                idMap[oldId] = match.id
            } else {
                idMap[oldId] = repository.addCategory(
                    name = category.name,
                    color = category.color,
                    parentId = newParentId,
                )
                importedCategories += 1
            }
        }

        val duplicateKeys = existingRecords
            .map { recordKey(it.categoryId, it.date, it.startTime, it.duration) }
            .toMutableSet()

        backup.records.forEach { record ->
            val newCategoryId = idMap[record.categoryId] ?: return@forEach
            val key = recordKey(newCategoryId, record.date, record.startTime, record.duration)
            if (duplicateKeys.add(key)) {
                repository.addRecord(
                    TimerRecordEntity(
                        categoryId = newCategoryId,
                        date = record.date,
                        startTime = record.startTime,
                        duration = record.duration,
                    ),
                )
                importedRecords += 1
            }
        }

        return ImportResult(
            categoryCount = importedCategories,
            recordCount = importedRecords,
        )
    }

    private fun recordKey(
        categoryId: Long,
        date: String,
        startTime: Long,
        duration: Int,
    ): String = "$categoryId|$date|$startTime|$duration"

    private fun csvEscape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    private companion object {
        val timeFormatter: DateTimeFormatter = DateTimeFormatter
            .ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(Locale.CHINA)
            .withZone(ZoneId.systemDefault())
    }
}

internal fun CategoryEntity.toBackupCategory(): BackupCategory =
    BackupCategory(
        id = id,
        name = name,
        color = color,
        parentId = parentId,
        createdAt = createdAt,
        sortOrder = sortOrder,
        archived = archived,
    )
