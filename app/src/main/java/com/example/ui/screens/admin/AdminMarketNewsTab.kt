package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
 * Mandatory reason (>= 3 chars) required before any action commits to Firestore + audit_logs.
 */
@Composable
fun AdminMarketNewsTab(
    s: MarketNewsStrings,
    marketListings: List<MarketListing>,
    newsItems: List<TeamNewsItem>,
    resultItems: List<TeamResultItem>,
    onReviewListing: (MarketListing, approve: Boolean, reason: String) -> Unit,
    onReviewNews: (TeamNewsItem, status: String?, pin: Boolean?, reason: String) -> Unit,
    onReviewResult: (TeamResultItem, status: String, reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val ready = reason.trim().length >= 3
    val pendingListings = marketListings.filter { it.status == "pending_approval" }
    val pendingNews = newsItems.filter { it.status == "pending_review" }
    val pendingResults = resultItems.filter { it.status == "pending_review" }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "admin_mn_reason") {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it.take(240) },
                label = { Text(s.marketReasonHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_market_news_reason")
            )
        }

        item(key = "hdr_mkt") {
            Text("${s.marketTitle} (${pendingListings.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = StadiumGoldBright)
        }
        if (pendingListings.isEmpty()) {
            item(key = "empty_mkt") { Text(s.marketEmptyReview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(pendingListings, key = { "mkt_${it.id}" }) { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF13151B),
                    border = BorderStroke(0.8.dp, StadiumGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${item.title} — ${item.finalPrice} ${item.currency}", fontWeight = FontWeight.Bold)
                        Text("${s.marketSellerLabel}: ${item.sellerName} • ${item.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onReviewListing(item, true, reason.trim()) }, enabled = ready, colors = ButtonDefaults.buttonColors(containerColor = LaneTeal, contentColor = Color(0xFF061614)), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text(s.marketApproveBtn, maxLines = 1)
                            }
                            OutlinedButton(onClick = { onReviewListing(item, false, reason.trim()) }, enabled = ready, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text(s.marketRejectBtn, color = HeartRed, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        item(key = "hdr_news") {
            Text("${s.newsTabLabel} (${pendingNews.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = StadiumGoldBright)
        }
        items(pendingNews, key = { "news_${it.id}" }) { item ->
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF13151B), border = BorderStroke(0.8.dp, StadiumGold.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.title, fontWeight = FontWeight.Bold)
                    Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onReviewNews(item, "published", null, reason.trim()) }, enabled = ready, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(s.marketApproveBtn, maxLines = 1) }
                        OutlinedButton(onClick = { onReviewNews(item, "rejected", null, reason.trim()) }, enabled = ready, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(s.marketRejectBtn, color = HeartRed, maxLines = 1) }
                    }
                }
            }
        }

        item(key = "hdr_res") {
            Text("${s.resultsTabLabel} (${pendingResults.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = StadiumGoldBright)
        }
        items(pendingResults, key = { "res_${it.id}" }) { r ->
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF13151B), border = BorderStroke(0.8.dp, StadiumGold.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${r.eventTitle} — ${r.resultValue}", fontWeight = FontWeight.Bold)
                    Text("${r.opponent} • ${r.dateLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onReviewResult(r, "official", reason.trim()) }, enabled = ready, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(s.marketApproveBtn, maxLines = 1) }
                        OutlinedButton(onClick = { onReviewResult(r, "rejected", reason.trim()) }, enabled = ready, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(s.marketRejectBtn, color = HeartRed, maxLines = 1) }
                    }
                }
            }
        }
    }
}
