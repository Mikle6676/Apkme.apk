package com.example.smsforwarder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val prefs = context.getSharedPreferences(Config.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(Config.KEY_LOGGED_IN, false)) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages[0].originatingAddress ?: "Unknown"
        val ts = messages[0].timestampMillis
        val body = messages.joinToString(separator = "") { it.messageBody ?: "" }
        val timeFormatted = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ts))

        val payload = buildString {
            append("پیامک جدید دریافت شد\n")
            append("فرستنده: $sender\n")
            append("زمان: $timeFormatted\n")
            append("متن: $body")
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TelegramSender.sendOrQueue(context.applicationContext, payload)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
