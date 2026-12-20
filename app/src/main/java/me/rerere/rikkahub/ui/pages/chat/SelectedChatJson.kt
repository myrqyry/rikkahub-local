package me.rerere.rikkahub.ui.pages.chat

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart

private val chatExportJson = Json { prettyPrint = true }

internal fun encodeSelectedChatJson(title: String, messages: List<UIMessage>): String {
    val rows = messages.mapNotNull { message ->
        val role = when (message.role) {
            MessageRole.USER -> "user"
            MessageRole.ASSISTANT -> "assistant"
            else -> return@mapNotNull null
        }
        val parts = message.parts.mapNotNull { part ->
            when (part) {
                is UIMessagePart.Text -> buildJsonObject {
                    put("type", "text")
                    put("text", part.text)
                }
                is UIMessagePart.Document -> buildJsonObject {
                    put("type", "document")
                    put("name", part.fileName)
                }
                is UIMessagePart.Image -> buildJsonObject { put("type", "image") }
                is UIMessagePart.Video -> buildJsonObject { put("type", "video") }
                is UIMessagePart.Audio -> buildJsonObject { put("type", "audio") }
                else -> null
            }
        }
        if (parts.isEmpty()) return@mapNotNull null
        buildJsonObject {
            put("role", role)
            put("parts", JsonArray(parts))
        }
    }
    return chatExportJson.encodeToString(buildJsonObject {
        put("schema", "voxa.chat-selection.v1")
        put("title", title)
        put("messages", JsonArray(rows))
    }) + "\n"
}
