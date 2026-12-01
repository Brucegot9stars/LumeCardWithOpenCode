package com.lumecard.shared.data

import com.lumecard.shared.model.CardType
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

enum class AiCardMode {
    AUTO,
    SPECIFY_KB,
    SPECIFY_BOTH,
}

data class AiCardRequest(
    val config: AiConfig,
    val mode: AiCardMode,
    val knowledgeBaseId: String? = null,
    val deckId: String? = null,
    val knowledgeBaseName: String? = null,
    val deckName: String? = null,
    val topic: String,
    val referenceMaterials: String,
    val additionalRequirements: String = "",
    val cardCount: Int,
    val systemPrompt: String,
    val appLanguage: String = "中文",
)

data class AiCardResult(
    val knowledgeBaseName: String,
    val deckName: String,
    val knowledgeBaseId: String,
    val deckId: String,
    val cardsCreated: Int,
    val cardIds: List<String>,
)

enum class AiCardError {
    NO_CONFIG,
    CONNECTION_FAILED,
    AUTH_FAILED,
    API_ERROR,
    PARSE_ERROR,
    RATE_LIMITED,
    TIMEOUT,
    NO_CONTENT,
    UNKNOWN,
}

data class AiCardException(
    val error: AiCardError,
    override val message: String,
) : Exception(message)

enum class LogEntryType {
    SYSTEM_PROMPT,
    USER_MESSAGE,
    API_REQUEST,
    API_RESPONSE,
    PARSE_RESULT,
    INFO,
    WARNING,
    ERROR,
}

data class LogEntry(
    val timestamp: Long,
    val type: LogEntryType,
    val title: String,
    val content: String,
    val batchIndex: Int = 0,
)

@Serializable
data class AiCardResponseJson(
    val knowledge_base_name: String = "",
    val deck_name: String = "",
    val cards: List<AiCardItemJson> = emptyList(),
)

/** Optional image reference produced by AI. Only user-provided paths / https URLs are allowed. */
@Serializable
data class AiMediaJson(
    val filePath: String = "",
    val caption: String = "",
    /** Per-image horizontal placement: "start", "center" or "end". Unknown values fall back to center. */
    val alignment: String = "center",
    /** Whether an oversized local source is downscaled on import. */
    val compress: Boolean = true,
)

@Serializable
data class AiCardItemJson(
    val title: String = "",
    val front: String = "",
    val back: String = "",
    val type: String = "BASIC",
    val tags: List<String> = emptyList(),
    val media: List<AiMediaJson> = emptyList(),
    val mediaTarget: String = "both",
    /** A malformed optional explanation should not discard an otherwise valid card. */
    @Serializable(with = AiExplanationSerializer::class)
    val explanation: String? = null,
)

internal object AiExplanationSerializer : JsonTransformingSerializer<String?>(String.serializer().nullable) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        (element as? JsonPrimitive)?.takeIf { it.isString } ?: JsonNull
}
