package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImageUtils
import com.example.data.MarketListing
import com.example.data.computeMarketFinalPrice
import com.example.localization.MarketNewsStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen(
    s: MarketNewsStrings,
    currentUserId: String,
    isJlnsAdmin: Boolean,
    publicListings: List<MarketListing>,
    myListings: List<MarketListing>,
    adminListings: List<MarketListing>,
    onSubmitListing: (
        title: String,
        description: String,
        price: Double,
        hasDiscount: Boolean,
        discountMode: String,
        discountValue: Double,
        photosBase64: List<String>
    ) -> Unit,
    onSellerToggleSold: (MarketListing, Boolean) -> Unit,
    onSellerResubmit: (MarketListing) -> Unit,
    onSellerEditResubmit: (
        listing: MarketListing,
        title: String,
        description: String,
        price: Double,
        hasDiscount: Boolean,
        discountMode: String,
        discountValue: Double,
        photosBase64: List<String>
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAdminReview: (MarketListing, approve: Boolean, reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var activeTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingListing by remember { mutableStateOf<MarketListing?>(null) }
    var reviewReason by remember { mutableStateOf("") }
    val pendingCount = adminListings.count { it.status == "pending_approval" }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text(s.marketTitle, fontWeight = FontWeight.ExtraBold)
                        Text(s.marketSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("market_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.padding(end = 8.dp).height(48.dp).testTag("market_add_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.marketAddBtn, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )

            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text(s.marketTabStore, maxLines = 1) })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text(s.marketTabMine, maxLines = 1) })
                if (isJlnsAdmin) {
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text(if (pendingCount > 0) "${s.marketTabReview} ($pendingCount)" else s.marketTabReview, maxLines = 1) }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (activeTab) {
                0 -> ListingFeed(
                    items = publicListings,
                    emptyText = s.marketEmptyStore,
                    s = s,
                    currentUserId = currentUserId,
                    isAdminReviewMode = false,
                    reviewReason = "",
                    onReasonChange = {},
                    onSellerToggleSold = onSellerToggleSold,
                    onSellerResubmit = onSellerResubmit,
                    onSellerEdit = { editingListing = it },
                    onAdminReview = onAdminReview
                )
                1 -> ListingFeed(
                    items = myListings,
                    emptyText = s.marketEmptyMine,
                    s = s,
                    currentUserId = currentUserId,
                    isAdminReviewMode = false,
                    reviewReason = "",
                    onReasonChange = {},
                    onSellerToggleSold = onSellerToggleSold,
                    onSellerResubmit = onSellerResubmit,
                    onSellerEdit = { editingListing = it },
                    onAdminReview = onAdminReview
                )
                2 -> if (isJlnsAdmin) {
                    ListingFeed(
                        items = adminListings,
                        emptyText = s.marketEmptyReview,
                        s = s,
                        currentUserId = currentUserId,
                        isAdminReviewMode = true,
                        reviewReason = reviewReason,
                        onReasonChange = { reviewReason = it.take(240) },
                        onSellerToggleSold = onSellerToggleSold,
                        onSellerResubmit = onSellerResubmit,
                        onSellerEdit = { editingListing = it },
                        onAdminReview = onAdminReview
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddMarketListingDialog(
            s = s,
            initial = null,
            onSubmit = { title, desc, price, hasDisc, mode, discVal, photos ->
                onSubmitListing(title, desc, price, hasDisc, mode, discVal, photos)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editingListing?.let { target ->
        AddMarketListingDialog(
            s = s,
            initial = target,
            onSubmit = { title, desc, price, hasDisc, mode, discVal, photos ->
                onSellerEditResubmit(target, title, desc, price, hasDisc, mode, discVal, photos)
                editingListing = null
            },
            onDismiss = { editingListing = null }
        )
    }
}

@Composable
private fun ListingFeed(
    items: List<MarketListing>,
    emptyText: String,
    s: MarketNewsStrings,
    currentUserId: String,
    isAdminReviewMode: Boolean,
    reviewReason: String,
    onReasonChange: (String) -> Unit,
    onSellerToggleSold: (MarketListing, Boolean) -> Unit,
    onSellerResubmit: (MarketListing) -> Unit,
    onSellerEdit: (MarketListing) -> Unit,
    onAdminReview: (MarketListing, Boolean, String) -> Unit
) {
    var showReasonError by remember { mutableStateOf(false) }
    val reasonReady = reviewReason.trim().length >= 3
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (isAdminReviewMode) {
            item(key = "market_admin_reason") {
                OutlinedTextField(
                    value = reviewReason,
                    onValueChange = {
                        onReasonChange(it)
                        if (it.trim().length >= 3) showReasonError = false
                    },
                    isError = showReasonError && !reasonReady,
                    label = { Text(s.marketReasonHint) },
                    supportingText = {
                        if (showReasonError && !reasonReady) {
                            Text(text = s.marketReasonHint, color = HeartRed, style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("market_admin_reason_input")
                )
            }
        }
        if (items.isEmpty()) {
            item(key = "market_empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Storefront, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(32.dp))
                        Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(items, key = { it.id.ifBlank { "${it.sellerUid}_${it.title}" } }) { item ->
                MarketListingCard(
                    item = item,
                    s = s,
                    isSeller = item.sellerUid == currentUserId,
                    isAdminReviewMode = isAdminReviewMode,
                    reviewReasonReady = reasonReady,
                    onToggleSold = { markSold -> onSellerToggleSold(item, markSold) },
                    onResubmit = { onSellerResubmit(item) },
                    onEdit = { onSellerEdit(item) },
                    onApprove = {
                        if (!reasonReady) showReasonError = true
                        else onAdminReview(item, true, reviewReason.trim())
                    },
                    onReject = {
                        if (!reasonReady) showReasonError = true
                        else onAdminReview(item, false, reviewReason.trim())
                    }
                )
            }
        }
    }
}

@Composable
private fun MarketListingCard(
    item: MarketListing,
    s: MarketNewsStrings,
    isSeller: Boolean,
    isAdminReviewMode: Boolean,
    reviewReasonReady: Boolean,
    onToggleSold: (Boolean) -> Unit,
    onResubmit: () -> Unit,
    onEdit: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val badgeColor = when (item.status) {
        "approved" -> LaneTeal
        "sold" -> HeartRed
        "rejected" -> HeartRed
        else -> StadiumGold
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.8.dp, if (item.status == "sold") HeartRed.copy(alpha = 0.55f) else StadiumGoldBright.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("market_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.photosBase64.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(item.photosBase64) { b64 ->
                        val bytes = remember(b64) { ImageUtils.decodeBase64Bytes(b64) }
                        if (bytes != null) {
                            AsyncImage(
                                model = bytes,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(180.dp)
                                    .aspectRatio(1.33f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0E1015))
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Surface(color = badgeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = s.marketStatusLabel(item.status),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${formatMoney(item.finalPrice)} ${item.currency}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = StadiumGoldBright
                )
                if (item.hasDiscount && item.finalPrice < item.price) {
                    Text(
                        text = "${formatMoney(item.price)} ${item.currency}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough
                    )
                    val discLabel = if (item.discountMode.equals("PERCENT", true)) {
                        "-${formatMoney(item.discountValue)}%"
                    } else {
                        "-${formatMoney(item.discountValue)} ${item.currency}"
                    }
                    Surface(color = HeartRed.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = discLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = HeartRed,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("${s.marketSellerLabel}: ${item.sellerName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (item.reviewReason.isNotBlank()) {
                Text(item.reviewReason, style = MaterialTheme.typography.labelSmall, color = if (item.status == "rejected") HeartRed else LaneTeal)
            }
            if (isSeller && !isAdminReviewMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (item.status == "approved") {
                        Button(
                            onClick = { onToggleSold(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = HeartRed, contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("market_mark_sold_${item.id}")
                        ) {
                            Icon(Icons.Filled.Sell, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.marketMarkSoldBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else if (item.status == "rejected" || item.status == "sold") {
                        OutlinedButton(
                            onClick = onResubmit,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("market_resubmit_${item.id}")
                        ) { Text(s.marketResubmitBtn, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("market_edit_${item.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = s.editBtn, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.editBtn, maxLines = 1)
                    }
                }
            }
            if (isAdminReviewMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (reviewReasonReady) LaneTeal else LaneTeal.copy(alpha = 0.45f),
                            contentColor = Color(0xFF061614)
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.marketApproveBtn, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = if (reviewReasonReady) HeartRed else HeartRed.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.marketRejectBtn, color = if (reviewReasonReady) HeartRed else HeartRed.copy(alpha = 0.55f), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMarketListingDialog(
    s: MarketNewsStrings,
    initial: MarketListing? = null,
    onSubmit: (String, String, Double, Boolean, String, Double, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var desc by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var priceText by remember(initial?.id) { mutableStateOf(initial?.let { formatMoney(it.price) }.orEmpty()) }
    var hasDiscount by remember(initial?.id) { mutableStateOf(initial?.hasDiscount ?: false) }
    var discountMode by remember(initial?.id) { mutableStateOf(initial?.discountMode?.ifBlank { "PERCENT" } ?: "PERCENT") }
    var discountText by remember(initial?.id) { mutableStateOf(if ((initial?.discountValue ?: 0.0) > 0.0) formatMoney(initial!!.discountValue) else "") }
    var photos by remember(initial?.id) { mutableStateOf(initial?.photosBase64.orEmpty()) }
    var processing by remember { mutableStateOf(false) }

    val basePrice = priceText.toDoubleOrNull() ?: 0.0
    val discVal = discountText.toDoubleOrNull() ?: 0.0
    val finalPrice = computeMarketFinalPrice(basePrice, hasDiscount, discountMode, discVal)

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                processing = true
                val remaining = (4 - photos.size).coerceAtLeast(0)
                val compressed = uris.take(remaining).mapNotNull { uri ->
                    ImageUtils.compressUriToBase64(context, uri, maxDimension = 720, maxBase64Length = 150_000)
                }
                photos = (photos + compressed).take(4)
                processing = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) s.marketEditTitle else s.marketAddBtn, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(s.marketPendingNotice, style = MaterialTheme.typography.labelSmall, color = StadiumGold)
                OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text(s.marketFieldTitle) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it.take(800) }, label = { Text(s.marketFieldDesc) }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(10) },
                    label = { Text(s.marketFieldPrice) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(s.marketHasDiscount, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = hasDiscount, onCheckedChange = { hasDiscount = it })
                }
                if (hasDiscount) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = discountMode == "PERCENT", onClick = { discountMode = "PERCENT" }, label = { Text(s.marketDiscountPercent) })
                        FilterChip(selected = discountMode == "FIXED", onClick = { discountMode = "FIXED" }, label = { Text(s.marketDiscountFixed) })
                    }
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                        label = { Text(s.marketDiscountValue) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${s.marketFinalPriceLabel}: ${formatMoney(finalPrice)} DZD",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = StadiumGoldBright
                    )
                    if (hasDiscount && finalPrice < basePrice) {
                        Text(
                            text = "${formatMoney(basePrice)} DZD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                }
                if (photos.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(photos.indices.toList(), key = { "sel_$it" }) { idx ->
                            val bytes = remember(photos[idx]) { ImageUtils.decodeBase64Bytes(photos[idx]) }
                            Box(modifier = Modifier.size(72.dp)) {
                                if (bytes != null) {
                                    AsyncImage(
                                        model = bytes,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                IconButton(
                                    onClick = { photos = photos.filterIndexed { i, _ -> i != idx } },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.Black.copy(alpha = 0.7f),
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = s.marketRemovePhotoDesc, tint = Color.White, modifier = Modifier.padding(3.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !processing && photos.size < 4,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${s.marketAddPhotoBtn} (${photos.size}/4)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title, desc, basePrice, hasDiscount, discountMode, discVal, photos) },
                enabled = !processing && title.trim().length >= 2 && desc.trim().length >= 4 && basePrice > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405))
            ) { Text(if (initial != null) s.marketResubmitBtn else s.marketSubmitBtn, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("×") }
        }
    )
}

private fun formatMoney(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale.US, "%.2f", value)
