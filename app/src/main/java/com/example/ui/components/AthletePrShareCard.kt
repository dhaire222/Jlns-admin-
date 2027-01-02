package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.localization.ChatAndSessionStrings
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import java.io.ByteArrayOutputStream

internal val CardSurfaceDark = Color(0xFF181B22)
internal val CardBgDark = Color(0xFF0F1115)
internal val CardBorderDark = Color(0xFF262A34)
internal val CardOrange = Color(0xFFFF6B2C)

/**
 * Renders a sleek 720x900 dark/orange/gold JPEG card summarizing an Athlete's real saved
 * Personal Records & streak, returned as Base64 for direct Story / Reel sharing.
 */
fun renderAthletePrCardBase64(
    displayName: String,
    handle: String,
    specialtyLabel: String,
    streakDays: Int,
    records: List<Pair<String, String>>
): String {
    val w = 720
    val h = 900
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(
                android.graphics.Color.parseColor("#0F1115"),
                android.graphics.Color.parseColor("#181B22"),
                android.graphics.Color.parseColor("#1E120C")
            ),
            null,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = android.graphics.Color.parseColor("#FF6B2C")
    }
    canvas.drawRoundRect(RectF(28f, 28f, w - 28f, h - 28f), 40f, 40f, borderPaint)

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#FF6B2C")
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("JLNS TRACK • PERSONAL RECORDS", w / 2f, 110f, brandPaint)

    val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 54f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(displayName.take(24), w / 2f, 200f, namePaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#D4AF37")
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("@${handle.ifBlank { "jlsn" }} • $specialtyLabel", w / 2f, 252f, subPaint)

    val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#181B22")
    }
    val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = android.graphics.Color.parseColor("#262A34")
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#9EA5B4")
        textSize = 26f
        textAlign = Paint.Align.LEFT
    }
    val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#FFD166")
        textSize = 42f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }

    var top = 330f
    val shown = records.take(4)
    if (shown.isEmpty()) {
        val emptyBox = RectF(64f, top, w - 64f, top + 120f)
        canvas.drawRoundRect(emptyBox, 24f, 24f, boxPaint)
        canvas.drawRoundRect(emptyBox, 24f, 24f, boxStroke)
        val centerPaint = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("JLNS ATHLETE • VERIFIED TRACK CARD", w / 2f, top + 72f, centerPaint)
        top += 150f
    } else {
        shown.forEach { (label, value) ->
            val rect = RectF(64f, top, w - 64f, top + 92f)
            canvas.drawRoundRect(rect, 22f, 22f, boxPaint)
            canvas.drawRoundRect(rect, 22f, 22f, boxStroke)
            canvas.drawText(label.take(22), 96f, top + 56f, labelPaint)
            canvas.drawText(value.take(16), w - 96f, top + 60f, valPaint)
            top += 110f
        }
    }

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    if (streakDays > 0) {
        canvas.drawText("🔥 $streakDays", w / 2f, h - 108f, footerPaint)
    }
    val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#9EA5B4")
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("jlsntrack.app", w / 2f, h - 62f, tagPaint)

    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
    bmp.recycle()
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@Composable
fun AthletePrShareDialog(
    profile: AthleteProfile,
    specialtyLabel: String,
    records: List<Pair<String, String>>,
    strings: ChatAndSessionStrings,
    cancelLabel: String,
    onShareAsStory: (photoBase64: String, caption: String) -> Unit,
    onShareAsReel: (caption: String) -> Unit,
    onDismiss: () -> Unit,
    streakDays: Int = 0
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurfaceDark,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StadiumGoldBright)
                Text(strings.prCardTitle, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.prCardSubtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB5BAC6))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(CardBgDark, Color(0xFF1F140E))),
                            RoundedCornerShape(18.dp)
                        )
                        .border(1.5.dp, CardOrange.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
                        .padding(16.dp)
                        .testTag("athlete_pr_share_preview_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            JlsnAppLogo(
                                size = 22.dp,
                                cornerRadius = 6.dp,
                                contentDescription = "JLSN Track"
                            )
                            Text(
                                text = "JLSN TRACK",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CardOrange
                            )
                        }
                        Text(
                            text = profile.displayName.ifBlank { "JLSN Athlete" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${profile.handle.ifBlank { "jlsn" }} • $specialtyLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = StadiumGoldBright
                        )
                        Spacer(Modifier.height(4.dp))
                        if (records.isEmpty()) {
                            Text(
                                text = strings.prCardEmptyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9EA5B4)
                            )
                        } else {
                            records.forEach { (eventLabel, mark) ->
                                Surface(
                                    color = CardSurfaceDark,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CardBorderDark),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(eventLabel, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB5BAC6))
                                        Text(
                                            text = mark,
                                            fontFamily = BarlowCondensedFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = StadiumGoldBright
                                        )
                                    }
                                }
                            }
                        }
                        if (streakDays > 0) {
                            Text(
                                text = "${strings.prCardStreakLabel}: 🔥 $streakDays",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val b64 = renderAthletePrCardBase64(
                            displayName = profile.displayName.ifBlank { "JLSN Athlete" },
                            handle = profile.handle,
                            specialtyLabel = specialtyLabel,
                            streakDays = streakDays,
                            records = records
                        )
                        val summary = if (records.isNotEmpty()) {
                            records.joinToString(" • ") { "${it.first}: ${it.second}" }
                        } else specialtyLabel
                        onShareAsStory(b64, "${strings.prCardTitle} — $summary #JLNS #PR")
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CardOrange, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pr_card_share_story_btn")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.prCardShareStoryBtn, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val summary = if (records.isNotEmpty()) {
                            records.joinToString(" • ") { "${it.first}: ${it.second}" }
                        } else specialtyLabel
                        onShareAsReel("${strings.prCardTitle}: ${profile.displayName} • $summary #JLNS #PR #${specialtyLabel.replace(" ", "_")}")
                        onDismiss()
                    },
                    border = BorderStroke(1.dp, StadiumGold.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pr_card_share_reel_btn")
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.prCardShareReelBtn, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(cancelLabel, color = Color(0xFFB5BAC6))
            }
        }
    )
}

@Composable
fun BlockedUsersManagementDialog(
    blockedUids: Set<String>,
    athletes: List<AthleteProfile>,
    strings: ChatAndSessionStrings,
    closeLabel: String,
    onUnblock: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val athletesMap = athletes.associateBy { it.userId.ifBlank { it.id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurfaceDark,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Block, contentDescription = null, tint = HeartRed)
                Text("${strings.blockedUsersTitle} (${blockedUids.size})", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.blockedUsersHint, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                if (blockedUids.isEmpty()) {
                    Text(strings.blockedUsersEmpty, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB5BAC6))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(blockedUids.toList(), key = { it }) { uid ->
                            val user = athletesMap[uid]
                            Surface(
                                color = CardBgDark,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CardBorderDark),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user?.displayName?.ifBlank { uid.take(12) } ?: uid.take(12),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${user?.handle?.ifBlank { "jlsn" } ?: "user"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF9EA5B4)
                                        )
                                    }
                                    TextButton(
                                        onClick = { onUnblock(uid) },
                                        modifier = Modifier.testTag("unblock_user_btn_$uid")
                                    ) {
                                        Text(strings.unblockUserAction, color = LaneTeal, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(closeLabel, color = Color.White)
            }
        }
    )
}
