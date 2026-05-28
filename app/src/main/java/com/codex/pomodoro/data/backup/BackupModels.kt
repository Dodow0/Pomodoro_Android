package com.codex.pomodoro.data.backup

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant

@Serializable
data class BackupPayload(
    val meta: BackupMeta = BackupMeta(),
    val categories: List<BackupCategory> = emptyList(),
    val records: List<BackupRecord> = emptyList(),
)

@Serializable
data class BackupMeta(
    val exportedAt: String = "",
    val appVersion: String = "1.0",
    val categoryCount: Int = 0,
    val recordCount: Int = 0,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupCategory(
    val id: Long? = null,
    val name: String,
    val color: String,
    val parentId: Long? = null,
    @JsonNames("createdAt", "created_at")
    @Serializable(with = FlexibleNullableLongSerializer::class)
    val createdAt: Long? = null,
    @JsonNames("sortOrder", "sort_order")
    @Serializable(with = FlexibleNullableLongSerializer::class)
    val sortOrder: Long? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val archived: Boolean = false,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class BackupRecord(
    val id: Long? = null,
    @JsonNames("categoryId", "category_id")
    val categoryId: Long,
    val date: String,
    @JsonNames("startTime", "start_time")
    val startTime: Long,
    val duration: Int,
)

@Serializable
data class ImportResult(
    val categoryCount: Int,
    val recordCount: Int,
)

object FlexibleBooleanSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleBoolean", PrimitiveKind.BOOLEAN)

    override fun serialize(encoder: Encoder, value: Boolean) {
        encoder.encodeBoolean(value)
    }

    override fun deserialize(decoder: Decoder): Boolean {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeBoolean()
        val primitive = jsonDecoder.decodeJsonElement().jsonPrimitive
        primitive.booleanOrNull?.let { return it }
        primitive.intOrNull?.let { return it != 0 }
        return primitive.contentOrNull?.lowercase() in setOf("true", "1", "yes")
    }
}

object FlexibleNullableLongSerializer : KSerializer<Long?> {
    private val delegate = Long.serializer().nullable

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Long?) {
        delegate.serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): Long? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeLong()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null

        val primitive = element.jsonPrimitive
        primitive.longOrNull?.let { return it }
        val content = primitive.contentOrNull.orEmpty()
        return content.toLongOrNull()
            ?: runCatching { Instant.parse(content).toEpochMilli() }.getOrNull()
    }
}
