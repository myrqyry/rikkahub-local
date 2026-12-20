package me.rerere.rikkahub.ui.pages.chat

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SelectedChatJsonTest {
    @Test
    fun preservesSelectedVisiblePartsWithoutPrivatePayloads() {
        val selected = listOf(
            UIMessage(role = MessageRole.USER, parts = listOf(
                UIMessagePart.Text("first\n聞く", buildJsonObject { put("private", "hidden metadata") }),
                UIMessagePart.Document("content://private/example", "notes.txt"),
            )),
            UIMessage(role = MessageRole.SYSTEM, parts = listOf(UIMessagePart.Text("hidden prompt"))),
            UIMessage(role = MessageRole.ASSISTANT, parts = listOf(
                UIMessagePart.Reasoning("hidden reasoning"),
                UIMessagePart.Image("content://private/image"),
                UIMessagePart.Text("second"),
            )),
        )

        val export = encodeSelectedChatJson("A small chat", selected)
        val root = Json.parseToJsonElement(export).jsonObject
        assertEquals("voxa.chat-selection.v1", root.getValue("schema").jsonPrimitive.content)
        assertEquals("A small chat", root.getValue("title").jsonPrimitive.content)
        val rows = root.getValue("messages").jsonArray.map { it.jsonObject }
        assertEquals(listOf("user", "assistant"), rows.map { it.getValue("role").jsonPrimitive.content })
        val parts = rows.flatMap { it.getValue("parts").jsonArray.map { part -> part.jsonObject } }
        assertEquals(listOf("text", "document", "image", "text"), parts.map { it.getValue("type").jsonPrimitive.content })
        assertEquals("first\n聞く", parts.first().getValue("text").jsonPrimitive.content)
        assertEquals("notes.txt", parts[1].getValue("name").jsonPrimitive.content)
        assertFalse(export.contains("content://"))
        assertFalse(export.contains("hidden"))
    }
}
