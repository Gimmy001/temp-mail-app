package com.tempmail.app.data.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = HydraCollectionSerializer::class)
data class HydraCollection<T>(
    val members: List<T> = emptyList(),
    val totalItems: Int = 0,
)

class HydraCollectionSerializer<T>(
    private val elementSerializer: KSerializer<T>,
) : KSerializer<HydraCollection<T>> {

    private val listSerializer = ListSerializer(elementSerializer)
    override val descriptor: SerialDescriptor = listSerializer.descriptor

    override fun deserialize(decoder: Decoder): HydraCollection<T> {
        val jsonDecoder = decoder as? JsonDecoder
            ?: error("HydraCollectionSerializer can only be used with JSON")
        val json = jsonDecoder.json
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonArray -> {
                val members = json.decodeFromJsonElement(listSerializer, element)
                HydraCollection(members = members, totalItems = members.size)
            }

            is JsonObject -> {
                val memberElement = element["hydra:member"]
                    ?: element["member"]
                    ?: element["items"]
                    ?: element["data"]
                val members = if (memberElement is JsonArray) {
                    json.decodeFromJsonElement(listSerializer, memberElement)
                } else {
                    emptyList()
                }
                val totalItems = element["hydra:totalItems"]?.jsonPrimitive?.intOrNull
                    ?: element["totalItems"]?.jsonPrimitive?.intOrNull
                    ?: members.size
                HydraCollection(members = members, totalItems = totalItems)
            }

            else -> HydraCollection()
        }
    }

    override fun serialize(encoder: Encoder, value: HydraCollection<T>) {
        listSerializer.serialize(encoder, value.members)
    }
}

@Serializable
data class DomainDto(
    val id: String = "",
    val domain: String = "",
    val isActive: Boolean = true,
    val isPrivate: Boolean = false,
)

@Serializable
data class AccountCredentialsRequest(
    val address: String,
    val password: String,
)

@Serializable
data class AccountDto(
    val id: String = "",
    val address: String = "",
    val quota: Long = 0,
    val used: Long = 0,
    val isDisabled: Boolean = false,
    val isDeleted: Boolean = false,
    val createdAt: String = "",
)

@Serializable
data class TokenResponse(
    val id: String = "",
    val token: String = "",
)

@Serializable
data class ParticipantDto(
    val name: String = "",
    val address: String = "",
)

@Serializable
data class MessageSummaryDto(
    val id: String = "",
    val from: ParticipantDto = ParticipantDto(),
    val to: List<ParticipantDto> = emptyList(),
    val subject: String = "",
    val intro: String = "",
    val seen: Boolean = false,
    val isDeleted: Boolean = false,
    val hasAttachments: Boolean = false,
    val size: Long = 0,
    val createdAt: String = "",
)

@Serializable
data class AttachmentDto(
    val id: String = "",
    val filename: String = "",
    val contentType: String = "application/octet-stream",
    val size: Long = 0,
    val downloadUrl: String = "",
)

@Serializable
data class MessageDetailDto(
    val id: String = "",
    val from: ParticipantDto = ParticipantDto(),
    val to: List<ParticipantDto> = emptyList(),
    val cc: List<String> = emptyList(),
    val subject: String = "",
    val seen: Boolean = false,
    val text: String? = null,
    val html: List<String> = emptyList(),
    val hasAttachments: Boolean = false,
    val attachments: List<AttachmentDto> = emptyList(),
    val size: Long = 0,
    val createdAt: String = "",
)
