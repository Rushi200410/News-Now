package com.marketpulse.net

import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject

data class TelegramCommand(
    val updateId: Long,
    val fromUserId: Long,
    val chatId: Long,
    val text: String,
    /** Message time in epoch seconds, used to ignore stale commands. */
    val dateSeconds: Long
)

/** Thin Telegram Bot API client: sendMessage and getUpdates. */
object TelegramClient {

    /** Sends an HTML message. Returns null on success or an error description. */
    fun sendMessage(token: String, chatId: String, html: String, parseHtml: Boolean = true): String? {
        if (token.isBlank() || chatId.isBlank()) return "Bot token or chat ID is empty"
        val formBuilder = FormBody.Builder()
            .add("chat_id", chatId)
            .add("text", html)
            .add("disable_web_page_preview", "true")
        if (parseHtml) formBuilder.add("parse_mode", "HTML")
        val form = formBuilder.build()
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendMessage")
            .post(form)
            .build()
        return try {
            Http.client.newCall(request).execute().use { response ->
                if (response.isSuccessful) null
                else {
                    val desc = runCatching {
                        JSONObject(response.body?.string().orEmpty()).optString("description")
                    }.getOrDefault("")
                    "Telegram HTTP ${response.code}: $desc"
                }
            }
        } catch (e: Exception) {
            "Network error: ${e.message}"
        }
    }

    /**
     * Fetches new updates after [lastUpdateId]. Returns the parsed text messages plus the
     * highest update_id seen (so non-text updates are also acknowledged).
     */
    fun getUpdates(token: String, lastUpdateId: Long, timeoutSec: Int = 0): Pair<List<TelegramCommand>, Long> {
        if (token.isBlank()) return emptyList<TelegramCommand>() to lastUpdateId
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/getUpdates?offset=${lastUpdateId + 1}&timeout=$timeoutSec")
            .build()

        Http.telegramClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("getUpdates HTTP ${response.code}")
            val root = JSONObject(response.body?.string().orEmpty())
            val result = root.optJSONArray("result") ?: return emptyList<TelegramCommand>() to lastUpdateId

            var maxId = lastUpdateId
            val commands = mutableListOf<TelegramCommand>()
            for (i in 0 until result.length()) {
                val update = result.getJSONObject(i)
                val updateId = update.getLong("update_id")
                if (updateId > maxId) maxId = updateId

                val message = update.optJSONObject("message") ?: continue
                val text = message.optString("text", "")
                if (text.isBlank()) continue
                val from = message.optJSONObject("from") ?: continue
                val chat = message.optJSONObject("chat") ?: continue
                commands += TelegramCommand(
                    updateId = updateId,
                    fromUserId = from.getLong("id"),
                    chatId = chat.getLong("id"),
                    text = text.trim(),
                    dateSeconds = message.optLong("date", 0L)
                )
            }
            return commands to maxId
        }
    }
}
