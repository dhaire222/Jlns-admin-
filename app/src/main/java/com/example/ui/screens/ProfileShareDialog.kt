package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AthleteProfile
import com.example.data.ProfileLinkConfig
import com.example.localization.LocalAppStrings
import com.example.ui.components.JlsnAppLogo
import com.example.ui.components.QrCodeImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun ProfileShareDialog(
    profile: AthleteProfile,
    onLinkCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val shareId = remember(profile.handle, profile.userId, profile.id) {
        ProfileLinkConfig.resolveShareId(profile)
    }
    val profileUrl = remember(shareId) {
        ProfileLinkConfig.buildProfileUrl(shareId)
    }
    val cleanHandle = remember(profile.handle) {
        profile.handle.trim().removePrefix("@")
    }
    val visibleName = remember(profile.displayName, cleanHandle) {
        profile.displayName.trim().ifBlank { if (cleanHandle.isNotBlank()) "@$cleanHandle" else "" }
    }

    // Best-effort publish of non-PII public preview fields into profile_links/{shareId}
    // so the web preview page and Android App Links resolve directly without exposing email/PII.
    LaunchedEffect(profile.userId, shareId, profile.displayName, profile.bio, profile.avatarPreset) {
        val currentUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        if (currentUid.isNotBlank() && (profile.userId.isBlank() || profile.userId == currentUid) && shareId.isNotBlank()) {
            val dbId = runCatching { context.getString(R.string.firestore_database_id).trim() }.getOrNull().orEmpty()
            if (dbId.isNotBlank() && dbId != "(default)") {
                runCatching {
                    val db = FirebaseFirestore.getInstance(dbId)
                    ProfileLinkConfig.publishProfileLink(db = db, profile = profile, uid = currentUid)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.qrCodeTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        RoundedCornerShape(20.dp)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            JlsnAppLogo(
                                size = 24.dp,
                                cornerRadius = 7.dp,
                                contentDescription = strings.appTitle
                            )
                            Text(
                                text = "JLSN TRACK",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        QrCodeImage(
                            content = profileUrl,
                            modifier = Modifier
                                .size(196.dp)
                                .testTag("profile_qr_code")
                        )
                        if (visibleName.isNotBlank()) {
                            Text(
                                text = visibleName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (cleanHandle.isNotBlank()) {
                            Text(
                                text = "@$cleanHandle",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Text(
                    text = strings.scanQrHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = profileUrl,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("JLNS Track Profile Link", profileUrl)
                            )
                            onLinkCopied()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_profile_link_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.copyLink, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val shareText = if (cleanHandle.isNotBlank() && visibleName.isNotBlank() && visibleName != "@$cleanHandle") {
                                "$visibleName (@$cleanHandle) • JLNS Track\n$profileUrl"
                            } else if (visibleName.isNotBlank()) {
                                "$visibleName • JLNS Track\n$profileUrl"
                            } else {
                                "JLNS Track\n$profileUrl"
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, strings.shareProfile))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_profile_intent_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.shareProfile, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        }
    )
}
