package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MessageReplyRef
import com.example.data.MuteDurationOption
import com.example.data.PinnedMessageRef
import com.example.localization.ChatAndSessionStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.StadiumGold

private val ChatCardBg = Color(0xFF181B22)
private val ChatBorder = Color(0xFF262A34)
private val ChatAccent = Color(0xFFFF6B2C)

@Composable
fun ReplyQuoteInsideBubble(
    replyTo: MessageReplyRef,
    isMine: Boolean,
    originalDeleted: Boolean,
    strings: ChatAndSessionStrings,
    onTapQuote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isMine) Color.Black.copy(alpha = 0.22f) else Color(0xFF0F1115).copy(alpha = 0.65f)
    val accent = if (originalDeleted) Color(0xFF9EA5B4) else ChatAccent
    val labelColor = if (isMine) Color.White else ChatAccent
    val bodyColor = if (isMine) Color.White.copy(alpha = 0.85f) else Color(0xFFD0D5E0)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(enabled = !originalDeleted, onClick = onTapQuote)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("quote_card_${replyTo.messageId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = replyTo.senderName.ifBlank { "JLSN" },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (originalDeleted) strings.originalDeletedQuote else replyTo.previewText.ifBlank { "…" },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontStyle = if (originalDeleted) FontStyle.Italic else FontStyle.Normal
                ),
                color = if (originalDeleted) Color(0xFF9EA5B4) else bodyColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ReplyPreviewInputBar(
    replyTo: MessageReplyRef,
    strings: ChatAndSessionStrings,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ChatCardBg,
        modifier = modifier
            .fillMaxWidth()
            .testTag("reply_preview_bar")
    ) {
        Column {
            HorizontalDivider(color = ChatBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ChatAccent)
                )
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = null,
                    tint = ChatAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.replyingToPrefix} ${replyTo.senderName}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ChatAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = replyTo.previewText.ifBlank { "…" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB5BAC6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_reply_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.replyAction,
                        tint = Color(0xFF9EA5B4),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PinnedMessageTopBanner(
    pinned: PinnedMessageRef,
    strings: ChatAndSessionStrings,
    canUnpin: Boolean,
    onJumpToPinned: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ChatCardBg,
        modifier = modifier
            .fillMaxWidth()
            .border(BorderStroke(0.5.dp, StadiumGold.copy(alpha = 0.4f)))
            .clickable(onClick = onJumpToPinned)
            .testTag("pinned_message_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = strings.pinnedMessageTitle,
                tint = StadiumGold,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${strings.pinnedMessageTitle} • ${pinned.senderName}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = StadiumGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pinned.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (canUnpin) {
                IconButton(
                    onClick = onUnpin,
                    modifier = Modifier.testTag("unpin_message_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.unpinAction,
                        tint = Color(0xFF9EA5B4),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun InChatSearchBar(
    query: String,
    matchCount: Int,
    activeMatchIndex: Int,
    strings: ChatAndSessionStrings,
    onQueryChange: (String) -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ChatCardBg,
        modifier = modifier
            .fillMaxWidth()
            .testTag("in_chat_search_bar")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(strings.searchInChatHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("in_chat_search_input")
                )
                if (query.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (matchCount > 0) strings.searchMatchCounter(activeMatchIndex + 1, matchCount) else "0",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (matchCount > 0) ChatAccent else Color(0xFF9EA5B4)
                    )
                    IconButton(onClick = onPrevMatch, enabled = matchCount > 0, modifier = Modifier.testTag("chat_search_prev_btn")) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                    }
                    IconButton(onClick = onNextMatch, enabled = matchCount > 0, modifier = Modifier.testTag("chat_search_next_btn")) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("chat_search_close_btn")) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                }
            }
            if (query.isNotBlank() && matchCount == 0) {
                Text(
                    text = strings.searchNoResults,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9EA5B4),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            HorizontalDivider(color = ChatBorder)
        }
    }
}

@Composable
fun MuteDurationDropdownMenu(
    expanded: Boolean,
    isMuted: Boolean,
    strings: ChatAndSessionStrings,
    onSelectDuration: (MuteDurationOption) -> Unit,
    onUnmute: () -> Unit,
    onDismiss: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (isMuted) {
            DropdownMenuItem(
                text = { Text(strings.unmuteAction, fontWeight = FontWeight.Bold, color = ChatAccent) },
                leadingIcon = { Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = ChatAccent) },
                onClick = {
                    onDismiss()
                    onUnmute()
                }
            )
            HorizontalDivider(color = ChatBorder)
        }
        MuteDurationOption.entries.forEach { option ->
            DropdownMenuItem(
                text = { Text(strings.muteLabel(option)) },
                leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = {
                    onDismiss()
                    onSelectDuration(option)
                }
            )
        }
    }
}

@Composable
fun MessageContextActionsDialog(
    strings: ChatAndSessionStrings,
    isPinned: Boolean,
    canPin: Boolean,
    canDelete: Boolean,
    canReport: Boolean,
    cancelLabel: String,
    deleteLabel: String,
    reportLabel: String,
    onReply: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChatCardBg,
        title = {
            Text(
                text = strings.replyAction,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ContextMenuRow(
                    icon = Icons.AutoMirrored.Filled.Reply,
                    label = strings.replyAction,
                    tint = ChatAccent,
                    testTag = "msg_action_reply",
                    onClick = {
                        onDismiss()
                        onReply()
                    }
                )
                if (canPin) {
                    ContextMenuRow(
                        icon = Icons.Filled.PushPin,
                        label = if (isPinned) strings.unpinAction else strings.pinAction,
                        tint = StadiumGold,
                        testTag = "msg_action_pin",
                        onClick = {
                            onDismiss()
                            onTogglePin()
                        }
                    )
                }
                if (canReport) {
                    ContextMenuRow(
                        icon = Icons.Filled.Flag,
                        label = reportLabel,
                        tint = StadiumGold,
                        testTag = "msg_action_report",
                        onClick = {
                            onDismiss()
                            onReport()
                        }
                    )
                }
                if (canDelete) {
                    ContextMenuRow(
                        icon = Icons.Filled.Delete,
                        label = deleteLabel,
                        tint = HeartRed,
                        testTag = "msg_action_delete",
                        onClick = {
                            onDismiss()
                            onDelete()
                        }
                    )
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
private fun ContextMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF0F1115),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ChatBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium)
        }
    }
}
