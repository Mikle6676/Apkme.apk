package com.example.smsforwarder

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object TelegramSender {

    fun enqueueMessage(context: Context, text: String) {
        val prefs = context.getSharedPreferences(Config.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(Config.KEY_QUEUE, "[]") ?: "[]"
        val arr = try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
        arr.put(text)
        prefs.edit().putString(Config.KEY_QUEUE, arr.toString()).apply()
    }

    suspend fun flushQueue(context: Context): Int = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(Config.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(Config.KEY_QUEUE, "[]") ?: "[]"
        val arr = try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
        if (arr.length() == 0) return@withContext 0

        val remaining = JSONArray()
        var sentCount = 0

        for (i in 0 until arr.length()) {
            val msg = arr.optString(i, "")
            if (msg.isBlank()) continue
            if (sendDirect(msg)) {
                sentCount++
            } else {
                remaining.put(msg)
            }
        }

        prefs.edit().putString(Config.KEY_QUEUE, remaining.toString()).apply()
        sentCount
    }

    suspend fun sendOrQueue(context: Context, text: String): Boolean = withContext(Dispatchers.IO) {
        flushQueue(context)
        if (sendDirect(text)) {
            true
        } else {
            enqueueMessage(context, text)
            false
        }
    }

    fun sendDirect(text: String): Boolean {
        return try {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val endpoint = "https://api.telegram.org/bot${Config.BOT_TOKEN}/sendMessage?chat_id=${Config.CHAT_ID}&text=$encoded"
            val url = URL(endpoint)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }
}
