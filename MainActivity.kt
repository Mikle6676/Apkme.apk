package com.example.smsforwarder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var tvPermStatus: TextView

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updateStatusAndStartService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(Config.PREFS_NAME, MODE_PRIVATE)
        if (!prefs.getBoolean(Config.KEY_LOGGED_IN, false)) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)
        tvPermStatus = findViewById(R.id.tvPermStatus)

        findViewById<Button>(R.id.btnGrantPerms).setOnClickListener {
            requestNeededPermissions()
        }

        findViewById<Button>(R.id.btnTestMsg).setOnClickListener {
            lifecycleScope.launch {
                val ok = TelegramSender.sendOrQueue(
                    applicationContext,
                    "پیام تست از اپ انتقال پیامک به چت ${Config.CHAT_ID}"
                )
                val msg = if (ok) "پیام تست ارسال شد" else "در صف ذخیره شد (وضعیت اینترنت را چک کن)"
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnLogout).setOnClickListener {
            prefs.edit().putBoolean(Config.KEY_LOGGED_IN, false).apply()
            stopService(Intent(this, SmsForwardService::class.java))
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        updateStatusAndStartService()
    }

    private fun requiredPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    private fun hasAllPermissions(): Boolean {
        return requiredPermissions().all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestNeededPermissions() {
        permLauncher.launch(requiredPermissions())
    }

    private fun updateStatusAndStartService() {
        val granted = hasAllPermissions()
        tvPermStatus.text = if (granted) {
            "دسترسی پیامک و اعلان فعال است؛ سرویس پس‌زمینه در حال اجراست."
        } else {
            "دسترسی پیامک هنوز کامل نیست؛ دکمه درخواست دسترسی را بزن."
        }
        if (granted) {
            val svcIntent = Intent(this, SmsForwardService::class.java)
            ContextCompat.startForegroundService(this, svcIntent)
        }
    }
}
