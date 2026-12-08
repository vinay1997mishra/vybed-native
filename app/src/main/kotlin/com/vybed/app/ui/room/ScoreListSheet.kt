package com.vybed.app.ui.room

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors

/**
 * Room Score List sheet — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity: `_RoomScoreListSheet`
 * (`screens/room_screen.dart:15649`) — "Room Score List", period
 * chips Daily / Monthly / Total, top-3 podium, then the rest (up to
 * 17 more), a help page, and compact scores (B / M / k). Flutter
 * loads each period from `roomGiftRanking(period)`; native has no
 * server ranking yet, so the period chips are local state over the
 * same rows (same pattern as [GiftRankingScreen] — Daily / Weekly /
 * Monthly tabs over one local list). The rows passed in are the
 * local placeholder ranking ([LocalGiftRanking] mapped) unless the
 * caller supplies real ones; the "You" row is highlighted when
 * [myUserId] matches.
 *
 * The help page text is verbatim Flutter (`_RoomScoreHelpPage`,
 * `room_screen.dart:15928`): how the room level upgrades, the
 * upgrade table, monthly rewards, how points are earned, and the
 * member contribution list.
 */

/** Score-list period (Flutter: 'day' / 'month' / 'lifetime'). */
enum class ScorePeriod(val label: String) {
    DAY("Daily"),
    MONTH("Monthly"),
    LIFETIME("Total"),
}

/** One score-list row: who, how many coins they sent. */
data class ScoreListEntry(
    val userId: String,
    val displayName: String,
    val scoreCoins: Long,
    val avatarUrl: String? = null,
)

/** Top-3 podium rows (Flutter: `_rows.take(3)`). */
fun scoreListTop3(rows: List<ScoreListEntry>): List<ScoreListEntry> = rows.take(3)

/** The rest of the list, max 17 (Flutter: `_rows.skip(3).take(17)`). */
fun scoreListRest(rows: List<ScoreListEntry>): List<ScoreListEntry> = rows.drop(3).take(17)

/** One help section (Flutter `_helpSection` title + body). */
data class ScoreHelpSection(val title: String, val body: String)

/** Help page sections, verbatim Flutter text. */
val SCORE_LIST_HELP_SECTIONS: List<ScoreHelpSection> = listOf(
    ScoreHelpSection(
        title = "How to upgrade the room level",
        body = "The room level grows with the total score of all members. Higher levels allow more admins and members.",
    ),
    ScoreHelpSection(
        title = "Upgrade table (admins / members)",
        body = "L1: 10 admins / 30 members\nL5: 15 admins / 100 members\nL10: 20 admins / 200 members\nL15: 25 admins / 300 members\nL20: 30 admins / 400 members\nL25: 35 admins / 500 members\nL30: 45 admins / 600 members\nRoom logo and themes upgrade at levels 5, 10, 15, 20, 25 and 30.",
    ),
    ScoreHelpSection(
        title = "Monthly rewards",
        body = "TOP1: Room cover frame 15 days + Room background 15 days + Rename tags 3 times\nTOP2: Room cover frame 15 days + Room background 15 days + Rename tags 2 times\nTOP3: Rename tags 1 time\nTOP4-10: Rename tags 1 time",
    ),
    ScoreHelpSection(
        title = "How points are earned",
        body = "Room activity 10 min: 81000 points/min (non-member), 162000/min (member)\nUse microphone 10 min: 81000 / 162000\nConsume in room: no limit, 1 point per coin, 2 points per coin (member)",
    ),
    ScoreHelpSection(
        title = "Member Contribution List",
        body = "The contribution list ranks members by the score they earned in this room (gifts sent + activity).",
    ),
)

/** Default rows: the local placeholder ranking, labelled sample data. */
fun defaultScoreListRows(): List<ScoreListEntry> =
    LocalGiftRanking.map {
        ScoreListEntry(
            userId = it.name,
            displayName = it.name,
            scoreCoins = it.coins,
        )
    }

@Composable
fun ScoreListSheet(
    roomName: String,
    rows: List<ScoreListEntry> = defaultScoreListRows(),
    myUserId: String? = null,
    onClose: () -> Unit,
) {
    var period by remember { mutableStateOf(ScorePeriod.DAY) }
    var showHelp by remember { mutableStateOf(false) }
    val top3 = scoreListTop3(rows)
    val rest = scoreListRest(rows)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF7B61FF),
                        Color(0xFF4A2E8A),
                        Color(0xFF1E0B33),
                    ),
                ),
            )
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            Text(
                text = "Room Score List",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showHelp = !showHelp }) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = "Help",
                    tint = Color.White,
                )
            }
        }
        Text(
            text = roomName,
            color = VybeDColors.Cream,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (showHelp) {
            Column {
                Text(
                    text = "Member group help",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().height(320.dp)) {
                    itemsIndexed(SCORE_LIST_HELP_SECTIONS) { _, section ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = section.title,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = section.body,
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Close",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable { showHelp = false }
                        .padding(6.dp),
                )
            }
            return@Column
        }

        // ---- Period chips ----
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ScorePeriod.entries.forEach { entry ->
                val isSelected = entry == period
                Text(
                    text = entry.label,
                    color = if (isSelected) Color(0xFF7B61FF) else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) Color.White else Color.Transparent)
                        .border(
                            1.dp,
                            Color.White.copy(alpha = 0.5f),
                            RoundedCornerShape(16.dp),
                        )
                        .clickable { period = entry }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Sample data — the server ranking is not connected yet.",
            color = VybeDColors.Cream,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (rows.isEmpty()) {
            Text(
                text = "No scores yet — send a gift to get on the list.",
                color = Color.White,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
            )
            return@Column
        }

        // ---- Top-3 podium ----
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth(),
        ) {
            top3.forEachIndexed { index, entry ->
                val rank = index + 1
                val ringColor = when (rank) {
                    1 -> Color(0xFFFFB11B)
                    2 -> Color(0xFFC0C8D8)
                    else -> Color(0xFFCD7F32)
                }
                val isMe = myUserId != null && entry.userId == myUserId
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        UserAvatar(
                            imageUrl = entry.avatarUrl,
                            displayName = entry.displayName,
                            modifier = Modifier
                                .size(56.dp)
                                .border(3.dp, ringColor, CircleShape),
                            background = VybeDColors.PurpleDeep,
                            textColor = VybeDColors.Gold,
                            fontSize = 18.sp,
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(ringColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$rank",
                                color = Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = compactCoinCount(entry.scoreCoins),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (isMe) "You" else entry.displayName,
                        color = VybeDColors.Cream,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Rest of the list ----
        LazyColumn(modifier = Modifier.fillMaxWidth().height(220.dp)) {
            itemsIndexed(rest) { index, entry ->
                val rank = index + 4
                val isMe = myUserId != null && entry.userId == myUserId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isMe) VybeDColors.Gold.copy(alpha = 0.18f)
                            else Color.Transparent,
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "$rank",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(28.dp),
                    )
                    UserAvatar(
                        imageUrl = entry.avatarUrl,
                        displayName = entry.displayName,
                        modifier = Modifier.size(32.dp),
                        background = VybeDColors.PurpleDeep,
                        textColor = VybeDColors.Gold,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isMe) "You" else entry.displayName,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = compactCoinCount(entry.scoreCoins),
                        color = VybeDColors.GoldBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}
