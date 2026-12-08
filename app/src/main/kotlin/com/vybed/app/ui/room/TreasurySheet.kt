package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Treasury Manage form — the Send / Withdraw sheet for ONE user
 * (Mr. Wrong, 2026-12-08 — FINAL).
 *
 * Opened from the Treasury Dashboard's Manage button
 * ([TreasuryDashboard]) with [initialUserId] prefilled, or on its
 * own with an empty ID field. Amount + Send moves coins Treasury ->
 * user wallet; amount + Withdraw moves them back user wallet ->
 * Treasury. Below the form is that user's history (or the full
 * Treasury history while no valid ID is entered), newest first.
 *
 * The coins form itself is [TreasuryCoinsForm], shared with the
 * full Manage screen ([TreasuryManageScreen]) — one form, two
 * entries, no duplicated logic.
 *
 * Standalone sheet content (same shape as [RoomOwnerPanel]): the
 * coordinator wraps it in the sheet/dialog and wires it into the
 * Owner Panel. Local-only — coins move in [TreasuryStore] state,
 * the server syncs them when the backend connects.
 *
 * ID rule (same as Change-my-ID): internal ID as-is, no padding.
 * 1-digit IDs ("5", "7") are allowed; empty, letters and all-zeros
 * ("0") are rejected.
 */

/** "dd MMM yyyy, HH:mm" for one history row (repo precedent: FamilyData). */
fun formatTreasuryTime(createdAtMillis: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(createdAtMillis))

/** One history row: what happened, signed amount, before/after, time. */
@Composable
fun TreasuryHistoryRow(
    record: TreasuryRecord,
    userName: (String) -> String,
) {
    val name = "${userName(record.userId)} (ID ${record.userId})"
    val (title, amountText, amountColor, detail) = when (record.direction) {
        TreasuryDirection.SEND -> Quad(
            "Sent to $name",
            "−${"%,d".format(record.amount)}",
            VybeDColors.Danger,
            "Wallet: ${"%,d".format(record.previousValue)} → ${"%,d".format(record.newValue)}",
        )
        TreasuryDirection.WITHDRAW -> Quad(
            "Withdrawn from $name",
            "+${"%,d".format(record.amount)}",
            VybeDColors.OnlineGreen,
            "Wallet: ${"%,d".format(record.previousValue)} → ${"%,d".format(record.newValue)}",
        )
        TreasuryDirection.DIAMOND_DEDUCT -> Quad(
            "Deducted ${"%,d".format(record.amount)} diamonds from $name",
            "−${"%,d".format(record.amount)} 💎",
            VybeDColors.Danger,
            "Diamonds: ${"%,d".format(record.previousValue)} → ${"%,d".format(record.newValue)}",
        )
        TreasuryDirection.VIP_GRANT -> Quad(
            if (record.newValue == 0L) "VIP removed from $name" else "VIP set to LV.${record.newValue} for $name",
            "LV.${record.previousValue} → LV.${record.newValue}",
            VybeDColors.Gold,
            "VIP level changed",
        )
        TreasuryDirection.FUND -> Quad(
            "Funded Treasury from my wallet",
            "+${"%,d".format(record.amount)}",
            VybeDColors.OnlineGreen,
            "Treasury: ${"%,d".format(record.previousValue)} → ${"%,d".format(record.newValue)}",
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${formatTreasuryTime(record.createdAtMillis)} • $detail • " +
                    "Treasury after: ${"%,d".format(record.treasuryBalanceAfter)}",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = amountText,
            color = amountColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

/** Tiny 4-tuple for the history-row text (no stdlib Quad). */
private data class Quad(val first: String, val second: String, val third: Color, val fourth: String)

/**
 * Shared coins form — amount field + Send (Treasury -> user) +
 * Withdraw (user -> Treasury). Used by [TreasurySheet] and by the
 * Wallet section of [TreasuryManageScreen]. [userId] is the
 * normalized internal ID, or null when no valid user is chosen yet
 * (the buttons then report the ID problem instead of moving
 * anything).
 */
@Composable
fun TreasuryCoinsForm(
    store: TreasuryStore,
    userId: String?,
    onNotice: (String) -> Unit,
) {
    val state by store.state.collectAsState()
    var amountText by remember { mutableStateOf("") }
    val userBalance = if (userId != null) treasuryUserBalance(state, userId) else 0L

    if (userId != null) {
        Text(
            text = "Wallet: ${"%,d".format(userBalance)} coins • " +
                "Treasury: ${"%,d".format(state.treasuryBalance)} coins",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
    OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
        label = { Text("Amount (coins)") },
        placeholder = { Text("e.g. 10000") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(12.dp))

    // ---- Send: Treasury -> user ----
    Button(
        onClick = {
            val error = store.send(userId ?: "", amountText)
            if (error != null) {
                onNotice(error)
            } else {
                val sent = parseTreasuryAmount(amountText) ?: 0L
                amountText = ""
                onNotice("Sent ${"%,d".format(sent)} coins to ID $userId (local only).")
            }
        },
        colors = ButtonDefaults.buttonColors(
            containerColor = VybeDColors.Gold,
            contentColor = Color.Black,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Send coins", fontWeight = FontWeight.ExtraBold)
    }
    Spacer(modifier = Modifier.height(8.dp))

    // ---- Withdraw: user -> Treasury ----
    OutlinedButton(
        onClick = {
            val error = store.withdraw(userId ?: "", amountText)
            if (error != null) {
                onNotice(error)
            } else {
                val taken = parseTreasuryAmount(amountText) ?: 0L
                amountText = ""
                onNotice("Withdrew ${"%,d".format(taken)} coins from ID $userId to the Treasury (local only).")
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Withdraw coins", color = Color.White, fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Send takes coins out of the Treasury; Withdraw takes them " +
            "out of the user's wallet and puts them back in the Treasury. " +
            "Coins move locally for now — the server syncs them when the " +
            "backend connects.",
        color = VybeDColors.Muted,
        fontSize = 12.sp,
    )
}

@Composable
fun TreasurySheet(
    store: TreasuryStore,
    initialUserId: String = "",
    userName: (String) -> String = { TREASURY_UNKNOWN_NAME },
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val state by store.state.collectAsState()
    var userIdText by remember { mutableStateOf(initialUserId) }

    // The user under management, if the ID field holds a valid one.
    val userId = validateTreasuryUserId(userIdText)
    val userBalance = if (userId != null) treasuryUserBalance(state, userId) else 0L
    // A valid ID shows only that user's history; otherwise the full
    // Treasury history (newest first), so the sheet is never empty.
    val shownHistory = if (userId != null) historyForUser(state, userId) else state.history

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Manage wallet",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Send coins from the Treasury to a user, or withdraw them back.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))

        // ---- Treasury balance ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VybeDColors.PurpleCard)
                .padding(16.dp),
        ) {
            Column {
                Text(
                    text = "Treasury balance",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
                Text(
                    text = "🪙 ${"%,d".format(state.treasuryBalance)}",
                    color = VybeDColors.Gold,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        // ---- User under management ----
        if (userId != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UserAvatar(
                    imageUrl = null,
                    displayName = userName(userId),
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userName(userId),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "ID $userId • Wallet: ${"%,d".format(userBalance)} coins",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = userIdText,
            onValueChange = { userIdText = it.filter { ch -> ch.isDigit() } },
            label = { Text("User ID (digits only)") },
            placeholder = { Text("e.g. 5") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))

        TreasuryCoinsForm(
            store = store,
            userId = userId,
            onNotice = onNotice,
        )
        Spacer(modifier = Modifier.height(20.dp))

        // ---- History ----
        Text(
            text = if (userId != null) "History for ID $userId" else "Treasury history",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (shownHistory.isEmpty()) {
            Text(
                text = if (userId != null) {
                    "No Treasury moves for this user yet."
                } else {
                    "No Treasury activity yet."
                },
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
        } else {
            shownHistory.forEach { record ->
                TreasuryHistoryRow(record = record, userName = userName)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
