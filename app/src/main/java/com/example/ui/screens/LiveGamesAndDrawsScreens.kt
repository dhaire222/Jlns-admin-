package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DrawRollResult
import com.example.data.DrawsEngine
import com.example.data.GameLeaderboardEntry
import com.example.data.LiveGameType
import com.example.localization.AppLanguage
import com.example.localization.expandedHubStringsFor
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.delay

// ---------------- 1. Four Live Games Hub (Lazy Loaded, Live Voice OFF by Default) ----------------

@Composable
fun LiveGamesHubScreen(
    selectedLanguage: AppLanguage,
    playerDisplayName: String,
    gamesEnabled: Boolean,
    isVerifiedAdmin: Boolean,
    onAdminToggleGames: (Boolean) -> Unit,
    closedTeamIds: Set<String> = emptySet(),
    playerTeamId: String = "",
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    var activeGame by remember { mutableStateOf(LiveGameType.REACTION_SPRINT) }
    // Optional Live Voice Chat MUST default to OFF; zero recorded voice notes allowed.
    var liveVoiceOn by remember { mutableStateOf(false) }
    var myScore by remember { mutableIntStateOf(0) }

    val leaderboard = remember(myScore, playerDisplayName, closedTeamIds, playerTeamId) {
        listOf(
            GameLeaderboardEntry(1, playerDisplayName, maxOf(myScore, 320), 200L, teamId = playerTeamId),
            GameLeaderboardEntry(2, "JLSN Runner", 260, 120L),
            GameLeaderboardEntry(3, "Track Pulse", 190, 60L)
        )
            .filter { entry -> entry.teamId.isBlank() || !closedTeamIds.contains(entry.teamId) }
            .sortedByDescending { it.score }
            .mapIndexed { idx, e -> e.copy(rank = idx + 1) }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("live_games_hub_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("games_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(hx.gamesTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${hx.gamesScoreLabel}: $myScore", style = MaterialTheme.typography.labelMedium, color = StadiumGoldBright, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 10.dp))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Admin instant kill-switch (exclusive to verified jlns-admin)
                if (isVerifiedAdmin) {
                    item(key = "admin_kill_switch") {
                        Surface(
                            color = StadiumGold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(hx.gamesAdminSwitchLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                                Switch(
                                    checked = gamesEnabled,
                                    onCheckedChange = onAdminToggleGames,
                                    modifier = Modifier.testTag("admin_games_kill_switch")
                                )
                            }
                        }
                    }
                }

                if (!gamesEnabled) {
                    item(key = "disabled_banner") {
                        Surface(
                            color = HeartRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, HeartRed.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        ) {
                            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = HeartRed)
                                Text(hx.gamesDisabledBanner, color = HeartRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Optional Live Voice Chat (OFF by default, no voice notes)
                    item(key = "voice_toggle") {
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (liveVoiceOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                        contentDescription = null,
                                        tint = if (liveVoiceOn) LaneTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(hx.gamesVoiceToggle, style = MaterialTheme.typography.labelLarge)
                                }
                                Switch(
                                    checked = liveVoiceOn,
                                    onCheckedChange = { liveVoiceOn = it },
                                    modifier = Modifier.testTag("games_live_voice_switch")
                                )
                            }
                        }
                    }

                    // 4 Game selector chips (lazy-load active game only)
                    item(key = "game_selector") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LiveGameType.entries, key = { it.key }) { game ->
                                FilterChip(
                                    selected = activeGame == game,
                                    onClick = { activeGame = game },
                                    label = { Text(hx.gameLabel(game), maxLines = 1) },
                                    modifier = Modifier.testTag("game_chip_${game.key.lowercase()}")
                                )
                            }
                        }
                    }

                    // Active playable mini-game container
                    item(key = "active_game_${activeGame.key}") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StadiumGold.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        ) {
                            when (activeGame) {
                                LiveGameType.REACTION_SPRINT -> ReactionSprintGame(
                                    startLabel = hx.gamesReactionStart,
                                    waitLabel = hx.gamesReactionWait,
                                    tapLabel = hx.gamesReactionTap,
                                    onScoreEarned = { myScore += it }
                                )
                                LiveGameType.TRIVIA_CLASH -> TriviaClashGame(
                                    selectedLanguage = selectedLanguage,
                                    nextLabel = hx.gamesTriviaNext,
                                    onScoreEarned = { myScore += it }
                                )
                                LiveGameType.CONNECT_4_BLITZ -> Connect4BlitzGame(
                                    resetLabel = hx.gamesConnectReset,
                                    onWin = { myScore += 50 }
                                )
                                LiveGameType.CARD_FLIP_MEMORY -> CardFlipMemoryGame(
                                    resetLabel = hx.gamesMemoryReset,
                                    onMatch = { myScore += 25 }
                                )
                            }
                        }
                    }
                }

                // Weekly Top-3 Leaderboard with editable prizes
                item(key = "leaderboard") {
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StadiumGoldBright)
                                Text(hx.gamesLeaderboardTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            leaderboard.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("#${entry.rank}  ${entry.displayName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${entry.score} pts • ${entry.prizeJl} JL", style = MaterialTheme.typography.labelMedium, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactionSprintGame(
    startLabel: String,
    waitLabel: String,
    tapLabel: String,
    onScoreEarned: (Int) -> Unit
) {
    // 0 = idle, 1 = waiting, 2 = go!
    var phase by remember { mutableIntStateOf(0) }
    var goTimeMs by remember { mutableLongStateOf(0L) }
    var resultText by remember { mutableStateOf("") }

    LaunchedEffect(phase) {
        if (phase == 1) {
            delay((1200L..2600L).random())
            goTimeMs = System.currentTimeMillis()
            phase = 2
        }
    }

    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    when (phase) {
                        1 -> Color(0xFF281F1A)
                        2 -> StadiumGoldBright
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                )
                .clickable {
                    when (phase) {
                        0 -> {
                            resultText = ""
                            phase = 1
                        }
                        1 -> {
                            resultText = "Too early!"
                            phase = 0
                        }
                        2 -> {
                            val reaction = (System.currentTimeMillis() - goTimeMs).coerceAtLeast(1L)
                            val pts = (600 - reaction).coerceIn(20, 500).toInt() / 5
                            resultText = "${reaction} ms (+$pts)"
                            onScoreEarned(pts)
                            phase = 0
                        }
                    }
                }
                .testTag("game_reaction_pad"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when (phase) {
                    1 -> waitLabel
                    2 -> tapLabel
                    else -> startLabel
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (phase == 2) Color(0xFF141821) else Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp)
            )
        }
        if (resultText.isNotBlank()) {
            Text(resultText, style = MaterialTheme.typography.labelLarge, color = LaneTeal, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TriviaClashGame(
    selectedLanguage: AppLanguage,
    nextLabel: String,
    onScoreEarned: (Int) -> Unit
) {
    val questions = remember(selectedLanguage) {
        when (selectedLanguage) {
            AppLanguage.AR -> listOf(
                Triple("ما هي أطول مسافة عدو سريع في أولمبياد المضمار؟", listOf("100m", "200m", "400m"), 2),
                Triple("أي منطقة زمنية يعتمدها سحب الجمعة؟", listOf("UTC", "Africa/Algiers", "EST"), 1),
                Triple("كم يوماً يستمر سحب اليوم jour أسبوعياً؟", listOf("5 أيام", "7 أيام", "يوم واحد"), 0)
            )
            AppLanguage.FR -> listOf(
                Triple("Quelle est la plus longue distance de sprint olympique ?", listOf("100m", "200m", "400m"), 2),
                Triple("Quel fuseau horaire régit le tirage du vendredi ?", listOf("UTC", "Africa/Algiers", "EST"), 1),
                Triple("Combien de jours le tirage jour est-il ouvert ?", listOf("5 jours", "7 jours", "1 jour"), 0)
            )
            AppLanguage.EN -> listOf(
                Triple("Which is the longest Olympic sprint event?", listOf("100m", "200m", "400m"), 2),
                Triple("Which timezone governs the Friday draw?", listOf("UTC", "Africa/Algiers", "EST"), 1),
                Triple("How many days per week is the jour draw open?", listOf("5 days", "7 days", "1 day"), 0)
            )
        }
    }
    var idx by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(-1) }
    val (q, options, correctIdx) = questions[idx]

    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(q, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        options.forEachIndexed { oIdx, label ->
            val bg = when {
                answered == -1 -> MaterialTheme.colorScheme.surfaceVariant
                oIdx == correctIdx -> LaneTeal.copy(alpha = 0.25f)
                oIdx == answered -> HeartRed.copy(alpha = 0.25f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
            Surface(
                color = bg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = answered == -1) {
                        answered = oIdx
                        if (oIdx == correctIdx) onScoreEarned(30)
                    }
            ) {
                Text(label, modifier = Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold)
            }
        }
        if (answered != -1) {
            Button(
                onClick = {
                    idx = (idx + 1) % questions.size
                    answered = -1
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text(nextLabel) }
        }
    }
}

@Composable
private fun Connect4BlitzGame(resetLabel: String, onWin: () -> Unit) {
    val rows = 5
    val cols = 6
    var board by remember { mutableStateOf(List(rows * cols) { 0 }) }
    var turn by remember { mutableIntStateOf(1) }
    var winner by remember { mutableIntStateOf(0) }

    fun checkWinner(b: List<Int>): Int {
        val dirs = listOf(1 to 0, 0 to 1, 1 to 1, 1 to -1)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val p = b[r * cols + c]
                if (p == 0) continue
                for ((dr, dc) in dirs) {
                    if ((1..3).all { k ->
                            val nr = r + dr * k
                            val nc = c + dc * k
                            nr in 0 until rows && nc in 0 until cols && b[nr * cols + nc] == p
                        }
                    ) return p
                }
            }
        }
        return 0
    }

    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (winner != 0) {
            Text(
                text = if (winner == 1) "Gold Wins! +50" else "Teal Wins!",
                color = if (winner == 1) StadiumGoldBright else LaneTeal,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (c in 0 until cols) {
                        val cell = board[r * cols + c]
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    when (cell) {
                                        1 -> StadiumGoldBright
                                        2 -> LaneTeal
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .clickable(enabled = winner == 0) {
                                    val targetRow = (rows - 1 downTo 0).firstOrNull { rr -> board[rr * cols + c] == 0 }
                                    if (targetRow != null) {
                                        val next = board.toMutableList().also { it[targetRow * cols + c] = turn }
                                        board = next
                                        val w = checkWinner(next)
                                        if (w != 0) {
                                            winner = w
                                            if (w == 1) onWin()
                                        } else {
                                            turn = if (turn == 1) 2 else 1
                                        }
                                    }
                                }
                        )
                    }
                }
            }
        }
        OutlinedButton(
            onClick = {
                board = List(rows * cols) { 0 }
                turn = 1
                winner = 0
            },
            modifier = Modifier.height(48.dp)
        ) { Text(resetLabel) }
    }
}

@Composable
private fun CardFlipMemoryGame(resetLabel: String, onMatch: () -> Unit) {
    val symbols = remember { listOf("A", "B", "C", "D") }
    var deck by remember { mutableStateOf((symbols + symbols).shuffled()) }
    var flipped by remember { mutableStateOf(emptySet<Int>()) }
    var matched by remember { mutableStateOf(emptySet<Int>()) }

    LaunchedEffect(flipped) {
        if (flipped.size == 2) {
            delay(450L)
            val pair = flipped.toList()
            if (deck[pair[0]] == deck[pair[1]]) {
                matched = matched + flipped
                onMatch()
            }
            flipped = emptySet()
        }
    }

    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (r in 0..1) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0..3) {
                    val idx = r * 4 + c
                    val shown = matched.contains(idx) || flipped.contains(idx)
                    Surface(
                        color = if (matched.contains(idx)) LaneTeal.copy(alpha = 0.25f) else if (shown) StadiumGold.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clickable(enabled = !shown && flipped.size < 2) { flipped = flipped + idx }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(if (shown) deck[idx] else "?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
        OutlinedButton(
            onClick = {
                deck = (symbols + symbols).shuffled()
                flipped = emptySet()
                matched = emptySet()
            },
            modifier = Modifier.height(48.dp)
        ) { Text(resetLabel) }
    }
}

// ---------------- 2. Four Independent Draws Screen (Africa/Algiers) ----------------

@Composable
fun FourDrawsDetailScreen(
    selectedLanguage: AppLanguage,
    balanceJl: Long,
    drawTickets: Long,
    rareTokens: Long,
    isTeamClosed: Boolean = false,
    onApplyLocalDrawResult: (DrawRollResult) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val jourOpen = remember { DrawsEngine.isJourOpenAlgiers() }
    val fridayOpen = remember { DrawsEngine.isFridayOpenAlgiers() }
    val closedTeamNote = when (selectedLanguage) {
        AppLanguage.AR -> "تم إغلاق هذا الفريق: السحوبات والجوائز متوقفة."
        AppLanguage.FR -> "Équipe fermée : tirages et prix suspendus."
        AppLanguage.EN -> "Team is closed: draws and prizes are paused."
    }
    var lastOutcome by remember { mutableStateOf<String?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("four_draws_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("draws_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Icon(Icons.Filled.Casino, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(hx.drawsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header_balances") {
                    Surface(
                        color = StadiumGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(hx.drawsAlgiersTzNote, style = MaterialTheme.typography.labelMedium, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$balanceJl JL", fontWeight = FontWeight.ExtraBold)
                                Text("Tickets: $drawTickets", fontWeight = FontWeight.Bold, color = LaneTeal)
                                Text("Apex TKN: $rareTokens", fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                            }
                            if (isTeamClosed) {
                                Text(
                                    closedTeamNote,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFF6B2C),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(hx.drawsAdminGiftOnly, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            lastOutcome?.let {
                                Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = LaneTeal)
                            }
                        }
                    }
                }

                item(key = "draw_jour") {
                    DrawCard(
                        title = hx.drawsJourTitle,
                        subtitle = if (jourOpen) hx.drawsJourOpen else hx.drawsJourRest,
                        enabled = !isTeamClosed && jourOpen,
                        accent = if (jourOpen) LaneTeal else StadiumGold,
                        buttonLabel = hx.drawsRollBtn,
                        testTag = "draw_jour_btn",
                        onRoll = {
                            val r = DrawsEngine.rollJour()
                            lastOutcome = r.label
                            onApplyLocalDrawResult(r)
                        }
                    )
                }

                item(key = "draw_friday") {
                    DrawCard(
                        title = hx.drawsFridayTitle,
                        subtitle = "${if (fridayOpen) hx.drawsFridayOpen else hx.drawsFridayClosed}\n${hx.drawsFridayOdds}",
                        enabled = !isTeamClosed && fridayOpen,
                        accent = StadiumGoldBright,
                        buttonLabel = hx.drawsRollBtn,
                        testTag = "draw_friday_btn",
                        onRoll = {
                            val r = DrawsEngine.rollFriday()
                            lastOutcome = r.label
                            onApplyLocalDrawResult(r)
                        }
                    )
                }

                item(key = "draw_win_loss") {
                    DrawCard(
                        title = hx.drawsWinLossTitle,
                        subtitle = hx.drawsWinLossDesc,
                        enabled = !isTeamClosed && drawTickets > 0L,
                        accent = Color(0xFFFF8A2B),
                        buttonLabel = hx.drawsRollBtn,
                        testTag = "draw_winloss_btn",
                        onRoll = {
                            // Server mirror: atomic Firestore transaction checks !isTeamClosed, tickets > 0 and balance never < 0.
                            val r = DrawsEngine.rollWinLoss(balanceJl, drawTickets)
                            lastOutcome = r.label
                            onApplyLocalDrawResult(r)
                        }
                    )
                }

                item(key = "draw_rare_token") {
                    DrawCard(
                        title = hx.drawsRareTokenTitle,
                        subtitle = hx.drawsRareTokenDesc,
                        enabled = !isTeamClosed && drawTickets > 0L,
                        accent = LaneTeal,
                        buttonLabel = hx.drawsRollBtn,
                        testTag = "draw_rare_btn",
                        onRoll = {
                            val r = DrawsEngine.rollRareToken(drawTickets)
                            lastOutcome = r.label
                            onApplyLocalDrawResult(r)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    accent: Color,
    buttonLabel: String,
    testTag: String,
    onRoll: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onRoll,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag(testTag)
            ) {
                Text(buttonLabel)
            }
        }
    }
}
