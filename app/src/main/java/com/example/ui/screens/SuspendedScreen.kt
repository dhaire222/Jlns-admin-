package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.RemainingCountdown
import com.example.localization.EconomyStrings
import com.example.ui.components.JlsnAppLogo
import com.example.ui.theme.HeartRed
import com.example.ui.theme.StadiumGold

@Composable
fun SuspendedAccountScreen(
    economyStrings: EconomyStrings,
    status: AccountStatus,
    reason: String?,
    suspendedUntilMs: Long?,
    nowMs: Long,
    onSignOut: () -> Unit
) {
    val countdown = RemainingCountdown.fromExpiryMs(suspendedUntilMs, nowMs)
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                    .border(1.dp, HeartRed.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JlsnAppLogo(
                    size = 40.dp,
                    cornerRadius = 11.dp,
                    contentDescription = "JLSN Track"
                )
                Box(
                    modifier = Modifier.size(58.dp).clip(CircleShape).background(HeartRed.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, tint = HeartRed, modifier = Modifier.size(30.dp))
                }
                Text(
                    text = if (status == AccountStatus.REMOVED) economyStrings.suspensionPermanentNotice else economyStrings.suspensionTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                if (countdown != null && !countdown.expired) {
                    Text(
                        text = String.format(economyStrings.countdownFormat, countdown.days, countdown.hours, countdown.minutes),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = StadiumGold
                    )
                }
                if (!reason.isNullOrBlank()) {
                    Text(
                        text = "${economyStrings.suspensionReasonLabel}: $reason",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("suspended_sign_out_btn")
                ) {
                    Text("Sign Out")
                }
            }
        }
    }
}
