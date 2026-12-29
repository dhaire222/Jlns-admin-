package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MarketListing
import com.example.data.TeamNewsItem
import com.example.data.TeamResultItem
import com.example.localization.MarketNewsStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright

/**
 * Exclusive `jlns-admin` review tab for Marketplace listings, Team News drafts, and Result drafts.
 * - Mandatory reason (>= 3 chars) with explicit inline validation feedback (never silently dead buttons).
 * - Allows `jlns-admin` to approve/publish or reject ANY pending listing, including its own.
 * - Per-item busy tracking prevents permanently stuck loading/disabled buttons on Firestore errors.
 */
@Composable
fun AdminMarketNewsTab(
    s: MarketNewsStrings,
    marketListings: List<MarketListing>,
    newsItems: List<TeamNewsItem>,
    resultItems: List<TeamResultItem>,
    isJlnsAdmin: Boolean = false,
    processingIds: Set<String> = emptySet(),
    inlineError: String? = null,
    onReviewListing: (MarketListing, approve: Boolean, reason: String) -> Unit,
    onReviewNews: (TeamNewsItem, status: String?, pin: Boolean?, reason: String) -> Unit,
    onReviewResult: (TeamResultItem, status: String, reason: String) -> Unit,
    onClearError: () -> Unit = {}
) {
    var reason by remember { mutableStateOf("") }
    var showReasonError by remember { mutableStateOf(false) }
    val trimmedReason = reason.trim()
    val ready = trimmedReason.length >= 3
    val pendingListings = marketListings.filter { it.status == "pending_approval" }
    val pendingNews = newsItems.filter { it.status == "pending_review" }
    val pendingResults = resultItems.filter { it.status == "pending_review" }

    val validateAndRun: (() -> Unit) -> Unit = { action ->
        onClearError()
        if (!isJlnsAdmin) {
            showReasonError = false
        } else if (!ready) {
            showReasonError = true
        } else {
            showReasonError = false
            action()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "admin_mn_reason") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it.take(240)
                        if (it.trim().length >= 3) showReasonError = false
                        onClearError()
                    },
                    isError = showReasonError && !ready,
                    label = { Text(s.marketReasonHint) },
                    supportingText = {
                        if (showReasonError && !ready) {
                            Text(
                                text = s.marketReasonHint,
                                color = HeartRed,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_market_news_reason")
                )
                if (!inlineError.isNullOrBlank()) {
                    Surface(
                        color = HeartRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, HeartRed.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().testTag("admin_market_inline_error")
                    ) {
                        Text(
                            text = inlineError,
                            color = HeartRed,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        item(key = "hdr_mkt") {
            Text(
                "${s.marketTitle} (${pendingListings.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = StadiumGoldBright
            )
        }
        if (pendingListings.isEmpty()) {
            item(key = "empty_mkt") {
                Text(
                    s.marketEmptyReview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(pendingListings, key = { "mkt_${it.id}" }) { item ->
                val itemBusy = processingIds.contains(item.id)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF13151B),
                    border = BorderStroke(0.8.dp, StadiumGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${item.title} — ${item.finalPrice} ${item.currency}", fontWeight = FontWeight.Bold)
                        Text(
                            "${s.marketSellerLabel}: ${item.sellerName.ifBlank { item.sellerUid.take(8) }} • ${item.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { validateAndRun { onReviewListing(item, true, trimmedReason) } },
                                enabled = isJlnsAdmin && !itemBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (ready) LaneTeal else LaneTeal.copy(alpha = 0.45f),
                                    contentColor = Color(0xFF061614)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_market_approve_${item.id}")
                            ) {
                                if (itemBusy) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF061614),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(s.marketApproveBtn, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { validateAndRun { onReviewListing(item, false, trimmedReason) } },
                                enabled = isJlnsAdmin && !itemBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_market_reject_${item.id}")
                            ) {
                                Text(
                                    s.marketRejectBtn,
                                    color = if (ready) HeartRed else HeartRed.copy(alpha = 0.55f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "hdr_news") {
            Text(
                "${s.newsTabLabel} (${pendingNews.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = StadiumGoldBright
            )
        }
        items(pendingNews, key = { "news_${it.id}" }) { item ->
            val itemBusy = processingIds.contains(item.id)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF13151B),
                border = BorderStroke(0.8.dp, StadiumGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.title, fontWeight = FontWeight.Bold)
                    Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { validateAndRun { onReviewNews(item, "published", null, trimmedReason) } },
                            enabled = isJlnsAdmin && !itemBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text(s.marketApproveBtn, maxLines = 1) }
                        OutlinedButton(
                            onClick = { validateAndRun { onReviewNews(item, "rejected", null, trimmedReason) } },
                            enabled = isJlnsAdmin && !itemBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text(s.marketRejectBtn, color = HeartRed, maxLines = 1) }
                    }
                }
            }
        }

        item(key = "hdr_res") {
            Text(
                "${s.resultsTabLabel} (${pendingResults.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = StadiumGoldBright
            )
        }
        items(pendingResults, key = { "res_${it.id}" }) { r ->
            val itemBusy = processingIds.contains(r.id)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF13151B),
                border = BorderStroke(0.8.dp, StadiumGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${r.eventTitle} — ${r.resultValue}", fontWeight = FontWeight.Bold)
                    Text("${r.opponent} • ${r.dateLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { validateAndRun { onReviewResult(r, "official", trimmedReason) } },
                            enabled = isJlnsAdmin && !itemBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text(s.marketApproveBtn, maxLines = 1) }
                        OutlinedButton(
                            onClick = { validateAndRun { onReviewResult(r, "rejected", trimmedReason) } },
                            enabled = isJlnsAdmin && !itemBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text(s.marketRejectBtn, color = HeartRed, maxLines = 1) }
                    }
                }
            }
        }
    }
}
