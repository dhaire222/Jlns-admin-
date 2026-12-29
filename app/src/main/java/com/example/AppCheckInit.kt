package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {

    private lateinit var sessionStore: LocalSessionStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1) تهيئة App Check بمعامل واحد فقط وبشكل آمن لا يسقط في وضع الطيران
        try {
            configureAppCheck(this)
        } catch (t: Throwable) {
            Log.w("MainActivity", "AppCheck skipped safely: ${t.message}")
        }

        // 2) قراءة جلسة المستخدم المحلية فوراً قبل أي نداء شبكة
        sessionStore = LocalSessionStore(applicationContext)
        val savedUid = sessionStore.getUid()
        val savedEmail = sessionStore.getEmail()
        val savedLang = sessionStore.getLanguage()
        val lastSyncMs = sessionStore.getLastSyncMs()

        setContent {
            // إذا كان لديك دالة الواجهة الرئيسية الحالية (مثل JLNSApp أو AppRoot)،
            // استبدل JlnsFallbackScreen بها ومرّر لها القيم المحفوظة أعلاه.
            JlnsFallbackScreen(
                savedUid = savedUid,
                savedEmail = savedEmail,
                savedLang = savedLang,
                lastSyncMs = lastSyncMs
            )
        }
    }

    /**
     * استدعِ هذه الدالة عند نجاح تسجيل الدخول أو تغيير اللغة أو إتمام مزامنة بالإنترنت.
     */
    fun saveSessionLocally(
        uid: String,
        email: String,
        language: String
    ) {
        if (::sessionStore.isInitialized) {
            sessionStore.saveUserProfile(
                uid = uid,
                email = email,
                language = language,
                lastSyncEpochMs = System.currentTimeMillis()
            )
        }
    }
}

@Composable
private fun JlnsFallbackScreen(
    savedUid: String,
    savedEmail: String,
    savedLang: String,
    lastSyncMs: Long
) {
    val bgColor = Color(0xFF0F1115)
    val textColor = Color.White
    val mutedColor = Color(0xFF9EA4B0)
    val accentColor = Color(0xFFFF6B2C)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "JLNS Track",
            color = accentColor,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (savedEmail.isNotBlank()) "مرحباً: $savedEmail" else "الوضع المحلي جاهز",
            color = textColor,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "اللغة: $savedLang | آخر مزامنة: $lastSyncMs",
            color = mutedColor,
            fontSize = 13.sp
        )
        if (savedUid.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "UID: $savedUid",
                color = mutedColor,
                fontSize = 12.sp
            )
        }
    }
}
