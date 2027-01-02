package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.CardCategory
import com.example.data.CardOwnershipStatus
import com.example.data.CardPurchaseReceipt
import com.example.data.CardRarity
import com.example.data.CosmeticTitle
import com.example.data.ProfileCardCatalogItem
import com.example.data.ProfileCardsPolicy
import com.example.localization.AppLanguage
import com.example.localization.profileCardsStringsFor
import com.example.localization.socialVaultStringsFor
import com.example.ui.components.CardBgDark
import com.example.ui.components.CardBorderDark
import com.example.ui.components.CardOrange
import com.example.ui.components.CardSurfaceDark
import com.example.ui.components.LuxuryCatalogCardView
import com.example.ui.components.LuxuryOwnedCardView
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTealBright
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch

/**
 * «البطاقات» (Profile-Linked Sports Cards) tab screen.
 *
 * - NO hardcoded default catalog cards: renders an elegant empty state until `jlns-admin`
 *   creates and publishes cards from inside the app.
 * - Manual JL-only purchase via Firestore Transaction (`purchaseProfileCardWithJl` CF)
 *   with idempotency key double-charge protection and receipt modal.
 * - Owners can pin/unpin an ACTIVE card on their Profile ID and share a privacy-safe card summary.
 */
@Composable
fun ProfileCardsScreen(
    selectedLanguage: AppLanguage,
    currentUser: AthleteProfile,
    currentUserId: String,
    jlBalance: Long,
    walletFrozen: Boolean,
    isVerifiedAdmin: Boolean,
    athletes: List<AthleteProfile>,
    bundle: ProfileCardsBundle,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = remember(selectedLanguage) { profileCardsStringsFor(selectedLanguage) }
    val svStrings = remember(selectedLanguage) { socialVaultStringsFor(selectedLanguage) }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Store, 1 = My Cards
    var selectedRarity by remember { mutableStateOf<CardRarity?>(null) }
    var selectedCategory by remember { mutableStateOf<CardCategory?>(null) }
    var confirmCard by remember { mutableStateOf<ProfileCardCatalogItem?>(null) }
    var isPurchasing by remember { mutableStateOf(false) }
    var latestReceipt by remember { mutableStateOf<CardPurchaseReceipt?>(null) }
    var showAdminManager by remember { mutableStateOf(false) }

    val ownedCardIds = remember(bundle.myOwnedCards) { bundle.myOwnedCards.map { it.cardId }.toSet() }

    val filteredStore = remember(bundle.publishedCatalog, selectedRarity, selectedCategory) {
        bundle.publishedCatalog.filter { card ->
            (selectedRarity == null || card.rarityEnum == selectedRarity) &&
                (selectedCategory == null || card.categoryEnum == selectedCategory)
        }
    }

    val filteredOwned = remember(bundle.myOwnedCards, selectedRarity, selectedCategory) {
        bundle.myOwnedCards.filter { card ->
            (selectedRarity == null || card.rarityEnum == selectedRarity) &&
                (selectedCategory == null || card.categoryEnum == selectedCategory)
        }
    }

    Surface(color = CardBgDark, modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Surface(color = CardSurfaceDark) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.screenTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = s.screenSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = StadiumGoldBright.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StadiumGoldBright.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Toll, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "$jlBalance JL",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StadiumGoldBright
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.profileIdLabel}: ${ProfileCardsPolicy.shortProfileId(currentUserId)} • ${s.syncedAutoNote}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB3BCCB),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isVerifiedAdmin) {
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showAdminManager = true },
                                border = BorderStroke(1.dp, CardOrange),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(48.dp).testTag("open_admin_cards_manager_button")
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = CardOrange, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.adminManageBtn, color = CardOrange, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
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
                    text = { Text("${s.tabStore} (${bundle.publishedCatalog.size})", maxLines = 1) },
                    modifier = Modifier.testTag("cards_tab_store")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("${s.tabMyCards} (${bundle.myOwnedCards.size})", maxLines = 1) },
                    modifier = Modifier.testTag("cards_tab_owned")
                )
            }

            // Rarity Filter Row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedRarity == null,
                        onClick = { selectedRarity = null },
                        label = { Text(s.filterAll, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CardOrange.copy(alpha = 0.24f),
                            selectedLabelColor = CardOrange
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
                items(CardRarity.entries) { rarity ->
                    FilterChip(
                        selected = selectedRarity == rarity,
                        onClick = { selectedRarity = if (selectedRarity == rarity) null else rarity },
                        label = { Text(s.rarityLabel(rarity), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CardOrange.copy(alpha = 0.24f),
                            selectedLabelColor = CardOrange
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            // Category Filter Row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CardCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = if (selectedCategory == category) null else category },
                        label = { Text(s.categoryLabel(category), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StadiumGoldBright.copy(alpha = 0.20f),
                            selectedLabelColor = StadiumGoldBright
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            // Content List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (activeTab == 0) {
                    if (filteredStore.isEmpty()) {
                        item {
                            CardsEmptyState(
                                title = s.emptyStoreTitle,
                                subtitle = s.emptyStoreSubtitle,
                                actionLabel = if (isVerifiedAdmin) s.adminManageBtn else null,
                                onAction = if (isVerifiedAdmin) ({ showAdminManager = true }) else null
                            )
                        }
                    } else {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(15.dp))
                                Text(s.touchShimmerHint, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                            }
                        }
                        items(filteredStore, key = { it.id }) { card ->
                            val isOwned = ownedCardIds.contains(card.id)
                            val supplyText = card.remainingSupply?.let { rem ->
                                s.supplyFormat.format(rem, card.maxSupply)
                            } ?: s.unlimitedSupply

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LuxuryCatalogCardView(
                                    item = card,
                                    profile = currentUser,
                                    ownerUid = currentUserId,
                                    strings = s
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${card.priceJl} JL",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = StadiumGoldBright
                                        )
                                        Text(
                                            text = supplyText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            when {
                                                isOwned -> onShowMessage(s.alreadyOwnedMsg)
                                                walletFrozen -> onShowMessage(s.frozenWalletMsg)
                                                jlBalance < card.priceJl -> onShowMessage(s.insufficientJlMsg)
                                                else -> confirmCard = card
                                            }
                                        },
                                        enabled = !isOwned && !card.isSoldOut && !isPurchasing,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isOwned) CardBorderDark else CardOrange,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp).testTag("buy_card_${card.id}")
                                    ) {
                                        Icon(
                                            if (isOwned) Icons.Filled.CheckCircle else Icons.Filled.ShoppingCart,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = when {
                                                isOwned -> s.ownedBadge
                                                card.isSoldOut -> s.soldOutBadge
                                                else -> s.buyBtn
                                            },
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredOwned.isEmpty()) {
                        item {
                            CardsEmptyState(
                                title = s.emptyOwnedTitle,
                                subtitle = s.emptyOwnedSubtitle,
                                actionLabel = s.tabStore,
                                onAction = { activeTab = 0 }
                            )
                        }
                    } else {
                        items(filteredOwned, key = { it.id }) { owned ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LuxuryOwnedCardView(
                                    owned = owned,
                                    profile = currentUser,
                                    strings = s
                                )
                                if (owned.statusEnum == CardOwnershipStatus.FROZEN) {
                                    Text(s.statusFrozenMsg, style = MaterialTheme.typography.labelSmall, color = HeartRed)
                                } else if (owned.statusEnum == CardOwnershipStatus.REVOKED) {
                                    Text(s.statusRevokedMsg, style = MaterialTheme.typography.labelSmall, color = HeartRed)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                bundle.repo.togglePinOwnedCard(
                                                    ownerUid = currentUserId,
                                                    targetCard = owned,
                                                    pin = !owned.isPinned,
                                                    allMyCards = bundle.myOwnedCards
                                                ).onSuccess {
                                                    onShowMessage(s.pinnedUpdatedMsg)
                                                }.onFailure { err ->
                                                    onShowMessage(err.localizedMessage ?: s.statusFrozenMsg)
                                                }
                                            }
                                        },
                                        enabled = owned.isActive,
                                        border = BorderStroke(1.dp, if (owned.isPinned) CardOrange else CardBorderDark),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("pin_card_${owned.cardId}")
                                    ) {
                                        Icon(
                                            Icons.Filled.PushPin,
                                            contentDescription = null,
                                            tint = if (owned.isPinned) CardOrange else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (owned.isPinned) s.unpinCardBtn else s.pinCardBtn,
                                            color = if (owned.isPinned) CardOrange else Color.White,
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val titleLabel = CosmeticTitle.fromKey(currentUser.cosmeticTitle)
                                                .takeIf { it != CosmeticTitle.NONE }
                                                ?.let { svStrings.cosmeticTitleLabel(it) }
                                            val shareText = ProfileCardsPolicy.buildSafeShareText(
                                                profile = currentUser,
                                                card = owned,
                                                rarityLabel = s.rarityLabel(owned.rarityEnum),
                                                cosmeticTitleLabel = titleLabel
                                            )
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, s.shareCardBtn))
                                        },
                                        border = BorderStroke(1.dp, StadiumGoldBright.copy(alpha = 0.55f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("share_card_${owned.cardId}")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(s.shareCardBtn, color = StadiumGoldBright, maxLines = 1)
                                    }
                                }
                                Text(
                                    text = s.sharePrivacyNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirm Manual Purchase Dialog
    confirmCard?.let { card ->
        AlertDialog(
            onDismissRequest = { if (!isPurchasing) confirmCard = null },
            containerColor = CardSurfaceDark,
            title = { Text(s.confirmBuyTitle, color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = s.confirmBuyBody.format(card.priceJl, card.title),
                    color = Color(0xFFCBD5E1)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isPurchasing = true
                        scope.launch {
                            bundle.repo.purchaseCard(
                                uid = currentUserId,
                                card = card,
                                isVerifiedAdmin = isVerifiedAdmin
                            ).onSuccess { receipt ->
                                confirmCard = null
                                latestReceipt = receipt
                                activeTab = 1
                            }.onFailure { err ->
                                val msg = when {
                                    err.message?.contains("ALREADY_OWNED") == true -> s.alreadyOwnedMsg
                                    err.message?.contains("INSUFFICIENT_JL") == true -> s.insufficientJlMsg
                                    err.message?.contains("WALLET_FROZEN") == true -> s.frozenWalletMsg
                                    err.message?.contains("SOLD_OUT") == true -> s.soldOutBadge
                                    else -> err.localizedMessage ?: s.insufficientJlMsg
                                }
                                onShowMessage(msg)
                            }
                            isPurchasing = false
                        }
                    },
                    enabled = !isPurchasing,
                    colors = ButtonDefaults.buttonColors(containerColor = CardOrange, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_buy_card_button")
                ) {
                    if (isPurchasing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text(s.confirmBuyAction, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCard = null }, enabled = !isPurchasing) {
                    Text(s.cancelBtn, color = Color(0xFF94A3B8))
                }
            }
        )
    }

    // Purchase Receipt Dialog
    latestReceipt?.let { receipt ->
        AlertDialog(
            onDismissRequest = { latestReceipt = null },
            containerColor = CardSurfaceDark,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LaneTealBright)
                    Text(s.purchaseSuccessTitle, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(receipt.cardTitle, color = StadiumGoldBright, fontWeight = FontWeight.ExtraBold)
                    ReceiptRow(s.receiptSerialLabel, "#${receipt.serialNumber.toString().padStart(4, '0')}")
                    ReceiptRow(s.receiptVerifyLabel, receipt.verificationId)
                    ReceiptRow(s.receiptRefLabel, receipt.referenceId)
                    ReceiptRow(s.receiptPaidLabel, "${receipt.paidJl} JL")
                    ReceiptRow(s.receiptRemainingLabel, "${receipt.remainingJl} JL")
                }
            },
            confirmButton = {
                Button(
                    onClick = { latestReceipt = null },
                    colors = ButtonDefaults.buttonColors(containerColor = CardOrange, contentColor = Color.White),
                    modifier = Modifier.testTag("close_receipt_button")
                ) {
                    Text(s.closeBtn)
                }
            }
        )
    }

    // Exclusive jlns-admin Manager Dialog
    AdminCardsManagerHost(
        visible = showAdminManager,
        selectedLanguage = selectedLanguage,
        isVerifiedAdmin = isVerifiedAdmin,
        adminUid = currentUserId,
        athletes = athletes,
        bundle = bundle,
        onShowMessage = onShowMessage,
        onDismiss = { showAdminManager = false }
    )
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CardsEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        color = CardSurfaceDark,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CardBorderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Style,
                    contentDescription = null,
                    tint = CardOrange.copy(alpha = 0.85f),
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onAction,
                        colors = ButtonDefaults.buttonColors(containerColor = CardOrange, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(actionLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
