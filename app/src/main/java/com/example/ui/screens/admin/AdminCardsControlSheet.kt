package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AthleteProfile
import com.example.data.CardCategory
import com.example.data.CardOwnershipStatus
import com.example.data.CardRarity
import com.example.data.ProfileCardCatalogItem
import com.example.data.ProfileCardsPolicy
import com.example.data.UserOwnedCard
import com.example.data.safePublicDisplayName
import com.example.localization.AppLanguage
import com.example.localization.profileCardsStringsFor
import com.example.ui.components.CardBgDark
import com.example.ui.components.CardBorderDark
import com.example.ui.components.CardOrange
import com.example.ui.components.CardSurfaceDark
import com.example.ui.components.parseCardHexColor
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTealBright
import com.example.ui.theme.StadiumGoldBright

private val PresetAccents = listOf(
    "FF6B2C" to "FFB74D",
    "F5C451" to "FFE082",
    "38BDF8" to "7DD3FC",
    "A855F7" to "E9D5FF",
    "34D399" to "A7F3D0"
)

private val PresetEmblems = listOf("flame", "bolt", "crown", "shield", "star", "trophy", "spark")

/**
 * Exclusive `jlns-admin` full-screen management sheet for the Profile Cards Store.
 *
 * SECURITY:
 *  - UI returns immediately when `!isVerifiedAdmin`.
 *  - Server-side `/firestore.rules` enforce `isJlnsAdmin()` (`daiaareziouk86@gmail.com`
 *    | UID `O1MrBd5ctxecoX97JUuzkwgQjrX2`, `email_verified == true`) on every write.
 *  - Every mutating action requires `adminReason` (>= 3 chars) and logs to `audit_logs`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCardsControlSheet(
    selectedLanguage: AppLanguage,
    isVerifiedAdmin: Boolean,
    catalogItems: List<ProfileCardCatalogItem>,
    ownedCards: List<UserOwnedCard>,
    athletes: List<AthleteProfile>,
    onUpsertCard: (ProfileCardCatalogItem, reason: String) -> Unit,
    onDeleteCard: (ProfileCardCatalogItem, reason: String) -> Unit,
    onGrantCard: (targetUid: String, ProfileCardCatalogItem, reason: String) -> Unit,
    onUpdateOwnershipStatus: (UserOwnedCard, CardOwnershipStatus, reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isVerifiedAdmin) return

    val s = remember(selectedLanguage) { profileCardsStringsFor(selectedLanguage) }
    var activeTab by remember { mutableIntStateOf(0) }
    var adminReason by remember { mutableStateOf("") }
    var reasonError by remember { mutableStateOf(false) }

    // Catalog editor state
    var editingId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("150") }
    var maxSupplyText by remember { mutableStateOf("0") }
    var seasonTag by remember { mutableStateOf("2027") }
    var editionStamp by remember { mutableStateOf("S27-V1") }
    var selectedRarity by remember { mutableStateOf(CardRarity.RARE) }
    var selectedCategory by remember { mutableStateOf(CardCategory.PERFORMANCE_IDENTITY) }
    var selectedAccentPair by remember { mutableStateOf(PresetAccents.first()) }
    var selectedEmblem by remember { mutableStateOf("flame") }
    var isPublished by remember { mutableStateOf(true) }
    var isHidden by remember { mutableStateOf(false) }

    // Grant state
    var selectedMemberUid by remember { mutableStateOf(athletes.firstOrNull()?.let { it.userId.ifBlank { it.id } }.orEmpty()) }
    var selectedGrantCardId by remember { mutableStateOf(catalogItems.firstOrNull()?.id.orEmpty()) }

    fun ensureReason(): String? {
        val clean = adminReason.trim()
        return if (clean.length >= 3) {
            reasonError = false
            clean
        } else {
            reasonError = true
            null
        }
    }

    fun resetEditor() {
        editingId = ""
        title = ""
        subtitle = ""
        priceText = "150"
        maxSupplyText = "0"
        seasonTag = "2027"
        editionStamp = "S27-V1"
        selectedRarity = CardRarity.RARE
        selectedCategory = CardCategory.PERFORMANCE_IDENTITY
        selectedAccentPair = PresetAccents.first()
        selectedEmblem = "flame"
        isPublished = true
        isHidden = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Scaffold(
            containerColor = CardBgDark,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Surface(color = CardSurfaceDark) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets(0))) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = CardOrange, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.adminSheetTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = s.adminSheetSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = onDismiss, modifier = Modifier.testTag("admin_cards_close_button")) {
                                Icon(Icons.Filled.Close, contentDescription = s.closeBtn, tint = Color.White)
                            }
                        }
                        TabRow(
                            selectedTabIndex = activeTab,
                            containerColor = CardSurfaceDark,
                            contentColor = CardOrange
                        ) {
                            Tab(
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                text = { Text(s.adminTabCatalog, maxLines = 1) },
                                modifier = Modifier.testTag("admin_cards_tab_catalog")
                            )
                            Tab(
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 },
                                text = { Text(s.adminTabOwnership, maxLines = 1) },
                                modifier = Modifier.testTag("admin_cards_tab_ownership")
                            )
                        }
                        HorizontalDivider(color = CardBorderDark)
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Mandatory Audit Reason Box
                item {
                    OutlinedTextField(
                        value = adminReason,
                        onValueChange = {
                            adminReason = it
                            if (reasonError && it.trim().length >= 3) reasonError = false
                        },
                        label = { Text(s.adminReasonHint) },
                        isError = reasonError,
                        supportingText = if (reasonError) {
                            { Text(s.adminReasonRequired, color = HeartRed) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_cards_reason_input")
                    )
                }

                if (activeTab == 0) {
                    // Create / Edit Form
                    item {
                        Surface(
                            color = CardSurfaceDark,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CardBorderDark)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = s.adminEditCardTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = StadiumGoldBright
                                    )
                                    if (editingId.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { resetEditor() },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(s.cancelBtn, maxLines = 1)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text(s.adminTitleHint) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_card_title_input")
                                )
                                OutlinedTextField(
                                    value = subtitle,
                                    onValueChange = { subtitle = it },
                                    label = { Text(s.adminSubtitleHint) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_card_subtitle_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = priceText,
                                        onValueChange = { priceText = it.filter(Char::isDigit) },
                                        label = { Text(s.adminPriceHint) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("admin_card_price_input")
                                    )
                                    OutlinedTextField(
                                        value = maxSupplyText,
                                        onValueChange = { maxSupplyText = it.filter(Char::isDigit) },
                                        label = { Text(s.adminMaxSupplyHint) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("admin_card_supply_input")
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = seasonTag,
                                        onValueChange = { seasonTag = it },
                                        label = { Text(s.adminSeasonHint) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = editionStamp,
                                        onValueChange = { editionStamp = it },
                                        label = { Text(s.adminEditionHint) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CardRarity.entries.forEach { rarity ->
                                        FilterChip(
                                            selected = selectedRarity == rarity,
                                            onClick = { selectedRarity = rarity },
                                            label = { Text(s.rarityLabel(rarity), maxLines = 1) }
                                        )
                                    }
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CardCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            label = { Text(s.categoryLabel(cat), maxLines = 1) }
                                        )
                                    }
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PresetAccents.forEach { pair ->
                                        val c = parseCardHexColor(pair.first, CardOrange)
                                        val isSelected = selectedAccentPair == pair
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                                                .clickable { selectedAccentPair = pair },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                            )
                                        }
                                    }
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PresetEmblems.forEach { emb ->
                                        FilterChip(
                                            selected = selectedEmblem == emb,
                                            onClick = { selectedEmblem = emb },
                                            label = { Text(emb, maxLines = 1) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(s.adminPublishedSwitch, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = isPublished, onCheckedChange = { isPublished = it })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(s.adminHiddenSwitch, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = isHidden, onCheckedChange = { isHidden = it })
                                }

                                Button(
                                    onClick = {
                                        val reason = ensureReason() ?: return@Button
                                        if (title.trim().length < 2) return@Button
                                        val item = ProfileCardCatalogItem(
                                            id = editingId,
                                            title = title.trim(),
                                            subtitle = subtitle.trim(),
                                            category = selectedCategory.key,
                                            rarity = selectedRarity.key,
                                            priceJl = priceText.toLongOrNull() ?: 0L,
                                            maxSupply = maxSupplyText.toLongOrNull() ?: 0L,
                                            seasonTag = seasonTag.trim().ifBlank { "2027" },
                                            editionStamp = editionStamp.trim().ifBlank { "S27-V1" },
                                            accentHex = selectedAccentPair.first,
                                            secondaryHex = selectedAccentPair.second,
                                            emblemKey = selectedEmblem,
                                            isPublished = isPublished,
                                            isHidden = isHidden
                                        )
                                        onUpsertCard(item, reason)
                                        resetEditor()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CardOrange, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_card_save_button")
                                ) {
                                    Text(s.adminSaveBtn, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Existing Catalog List
                    if (catalogItems.isEmpty()) {
                        item {
                            Text(
                                text = s.adminNoCatalogItems,
                                color = Color(0xFF94A3B8),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(catalogItems, key = { it.id }) { card ->
                            Surface(
                                color = CardSurfaceDark,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CardBorderDark)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = card.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${s.rarityLabel(card.rarityEnum)} • ${card.priceJl} JL • ${card.mintedCount}/${if (card.maxSupply > 0) card.maxSupply else "∞"}",
                                            color = Color(0xFF94A3B8),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingId = card.id
                                        title = card.title
                                        subtitle = card.subtitle
                                        priceText = card.priceJl.toString()
                                        maxSupplyText = card.maxSupply.toString()
                                        seasonTag = card.seasonTag
                                        editionStamp = card.editionStamp
                                        selectedRarity = card.rarityEnum
                                        selectedCategory = card.categoryEnum
                                        selectedAccentPair = card.accentHex to card.secondaryHex
                                        selectedEmblem = card.emblemKey
                                        isPublished = card.isPublished
                                        isHidden = card.isHidden
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = s.adminEditCardTitle, tint = StadiumGoldBright)
                                    }
                                    IconButton(onClick = {
                                        val reason = ensureReason() ?: return@IconButton
                                        onUpsertCard(card.copy(isHidden = !card.isHidden), reason)
                                    }) {
                                        Icon(
                                            if (card.isHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                            contentDescription = if (card.isHidden) s.adminShowBtn else s.adminHideBtn,
                                            tint = if (card.isHidden) LaneTealBright else Color(0xFF94A3B8)
                                        )
                                    }
                                    IconButton(onClick = {
                                        val reason = ensureReason() ?: return@IconButton
                                        onDeleteCard(card, reason)
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = s.adminDeleteBtn, tint = HeartRed)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Tab 2: Grants & Ownership Moderation
                    item {
                        Surface(
                            color = CardSurfaceDark,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CardBorderDark)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = s.adminGrantCardTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StadiumGoldBright
                                )
                                Text(s.adminSelectMember, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                if (athletes.isEmpty()) {
                                    Text(s.adminNoMembers, color = Color(0xFF94A3B8))
                                } else {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        athletes.take(18).forEach { ath ->
                                            val uid = ath.userId.ifBlank { ath.id }
                                            FilterChip(
                                                selected = selectedMemberUid == uid,
                                                onClick = { selectedMemberUid = uid },
                                                label = { Text(ath.safePublicDisplayName("Athlete").take(14), maxLines = 1) }
                                            )
                                        }
                                    }
                                }
                                Text(s.adminSelectCard, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                if (catalogItems.isEmpty()) {
                                    Text(s.adminNoCatalogItems, color = Color(0xFF94A3B8))
                                } else {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        catalogItems.forEach { card ->
                                            FilterChip(
                                                selected = selectedGrantCardId == card.id,
                                                onClick = { selectedGrantCardId = card.id },
                                                label = { Text(card.title.take(16), maxLines = 1) }
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        val reason = ensureReason() ?: return@Button
                                        val targetCard = catalogItems.firstOrNull { it.id == selectedGrantCardId } ?: return@Button
                                        if (selectedMemberUid.isBlank()) return@Button
                                        onGrantCard(selectedMemberUid, targetCard, reason)
                                    },
                                    enabled = selectedMemberUid.isNotBlank() && catalogItems.any { it.id == selectedGrantCardId },
                                    colors = ButtonDefaults.buttonColors(containerColor = CardOrange, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_grant_card_button")
                                ) {
                                    Text(s.adminGrantBtn, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (ownedCards.isEmpty()) {
                        item {
                            Text(s.adminNoOwnedItems, color = Color(0xFF94A3B8))
                        }
                    } else {
                        items(ownedCards, key = { it.id }) { owned ->
                            Surface(
                                color = CardSurfaceDark,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CardBorderDark)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${owned.cardTitle} ${owned.formattedSerial}",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "ID: ${ProfileCardsPolicy.shortProfileId(owned.ownerUid)} • ${owned.verificationId} • ${s.statusLabel(owned.statusEnum)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = Color(0xFF94A3B8)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val reason = ensureReason() ?: return@OutlinedButton
                                                val next = if (owned.statusEnum == CardOwnershipStatus.FROZEN) {
                                                    CardOwnershipStatus.ACTIVE
                                                } else {
                                                    CardOwnershipStatus.FROZEN
                                                }
                                                onUpdateOwnershipStatus(owned, next, reason)
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text(
                                                text = if (owned.statusEnum == CardOwnershipStatus.FROZEN) s.adminUnfreezeBtn else s.adminFreezeBtn,
                                                maxLines = 1
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val reason = ensureReason() ?: return@OutlinedButton
                                                onUpdateOwnershipStatus(owned, CardOwnershipStatus.REVOKED, reason)
                                            },
                                            enabled = owned.statusEnum != CardOwnershipStatus.REVOKED,
                                            border = BorderStroke(1.dp, HeartRed.copy(alpha = 0.65f)),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text(s.adminRevokeBtn, color = HeartRed, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
