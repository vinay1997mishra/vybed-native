package com.vybed.app.ui.family

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * Family vault — Phase 7, Part 1 (LOCAL ONLY, no backend).
 *
 * Flutter parity (`family_rules.dart` + `family_detail_screen.dart`):
 * the vault is the family's shared pot. Coins land here from level-up
 * rewards ([familyUpgradeVaultReward] — paid automatically by
 * [FamilyStore.addExp] on every level gained) and from the monthly
 * top-10 rewards ([familyMonthlyVaultReward] — seeded locally for the
 * placeholder families). The vault is at the disposal of the family
 * leader: only the Owner can withdraw; any member can contribute
 * (their own coins are cut at once via [AppState]).
 * Every movement is recorded in the vault history (newest first).
 */
@Composable
fun FamilyVaultScreen(
    family: Family,
    store: FamilyStore,
    appState: AppState,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
) {
    var contributeText by remember { mutableStateOf("") }
    var withdrawText by remember { mutableStateOf("") }
    val isOwner = family.myRole == FamilyRole.OWNER

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = ::goBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            Text(
                text = "Family vault",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // ---- Balance card ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Savings,
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Vault balance",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "%,d coins".format(family.vaultBalance),
                    color = VybeDColors.Gold,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    "Level-up rewards and monthly top-10 rewards land here. " +
                        "Only the Owner can withdraw — the vault is at the " +
                        "disposal of the family leader.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Contribute (any member) ----
            Text(
                "Contribute to the vault",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = contributeText,
                onValueChange = { contributeText = it.filter { ch -> ch.isDigit() } },
                placeholder = { Text("Amount in coins", color = VybeDColors.Muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                colors = vaultFieldColors(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Gold)
                    .clickable {
                        navGuard.tryNavigate {
                            val amount = contributeText.toLongOrNull()
                            when {
                                amount == null || amount <= 0L -> notice("Enter an amount above 0.")
                                !appState.adjustCoins(-amount) -> notice("Not enough coins in your wallet.")
                                else -> {
                                    store.contributeToVault(amount)
                                    appState.addTransaction(
                                        label = "Contributed to family vault",
                                        coinsDelta = -amount,
                                        diamondsDelta = 0L,
                                    )
                                    contributeText = ""
                                    notice("Contributed $amount coins to the vault.")
                                }
                            }
                        }
                    }
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Contribute",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Withdraw (Owner only) ----
            Text(
                "Withdraw from the vault",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (!isOwner) {
                Text(
                    "Only the Owner (${family.members.firstOrNull { it.role == FamilyRole.OWNER }?.name ?: "the leader"}) can withdraw from the vault — you are ${family.myRole.label}.",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = withdrawText,
                onValueChange = { withdrawText = it.filter { ch -> ch.isDigit() } },
                placeholder = { Text("Amount in coins", color = VybeDColors.Muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                colors = vaultFieldColors(),
                enabled = isOwner,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isOwner) VybeDColors.Gold else VybeDColors.PurpleMid)
                    .clickable(enabled = isOwner) {
                        navGuard.tryNavigate {
                            val amount = withdrawText.toLongOrNull()
                            when {
                                amount == null || amount <= 0L -> notice("Enter an amount above 0.")
                                amount > family.vaultBalance -> notice("Not enough in the vault (${family.vaultBalance} coins).")
                                store.withdrawFromVault(amount) -> {
                                    appState.adjustCoins(amount)
                                    appState.addTransaction(
                                        label = "Withdrew from family vault",
                                        coinsDelta = amount,
                                        diamondsDelta = 0L,
                                    )
                                    withdrawText = ""
                                    notice("Withdrew $amount coins from the vault.")
                                }
                                else -> notice("Only the Owner can withdraw.")
                            }
                        }
                    }
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Withdraw",
                    color = if (isOwner) Color.Black else VybeDColors.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- History ----
            Text(
                "Vault history",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (family.vaultHistory.isEmpty()) {
                Text(
                    "No vault activity yet — level up the family to earn vault rewards.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            } else {
                family.vaultHistory.forEach { tx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleCard)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.label,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = tx.time,
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = (if (tx.amount >= 0) "+" else "") + "%,d".format(tx.amount),
                            color = if (tx.amount >= 0) VybeDColors.OnlineGreen else VybeDColors.Danger,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Reward tables (Flutter family rules) ----
            Text(
                "How the vault earns",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Level-up rewards",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            familyUpgradeVaultRewardTable().forEach { (band, coins) ->
                VaultTableRow(label = band, value = "%,d coins".format(coins))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Monthly top-10 rewards (settled on the 1st of each month)",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            listOf(
                "Rank #1" to familyMonthlyVaultReward(1),
                "Rank #2" to familyMonthlyVaultReward(2),
                "Rank #3" to familyMonthlyVaultReward(3),
                "Rank #4–6" to familyMonthlyVaultReward(4),
                "Rank #7–10" to familyMonthlyVaultReward(7),
            ).forEach { (label, coins) ->
                VaultTableRow(label = label, value = "%,d coins".format(coins))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VaultTableRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VybeDColors.PurpleCard)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = VybeDColors.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
private fun vaultFieldColors() = TextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedContainerColor = VybeDColors.PurpleMid,
    unfocusedContainerColor = VybeDColors.PurpleMid,
    focusedIndicatorColor = VybeDColors.Gold,
    unfocusedIndicatorColor = VybeDColors.PurpleLight,
    cursorColor = VybeDColors.Gold,
    disabledTextColor = VybeDColors.Muted,
    disabledContainerColor = VybeDColors.PurpleMid,
    disabledIndicatorColor = VybeDColors.PurpleLight,
)
