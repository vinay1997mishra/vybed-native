package com.vybed.app.ui.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Role wallet detail — Phase 8 follow-up (Wallet gaps).
 *
 * Flutter parity (`screens/wallet_detail_screens.dart`, RoleWalletDetailScreen):
 * title, balance, lock action (set/change credential), Send Coins form.
 * The credential dialog mirrors Flutter: new credential + confirm, and
 * the current credential first when one is already set. Coin sellers use
 * a 4-digit numeric PIN; merchants use free text (6–32 chars).
 *
 * LOCAL SCOPE: credential set/change/verify are real (SHA-256 hash in
 * prefs). The balance is 0 until the backend syncs it, and Send Coins
 * validates receiver/amount/credential locally, then says plainly that
 * the transfer needs the server — nothing is sent, nothing is faked.
 */
@Composable
fun RoleWalletScreen(type: RoleWalletType, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { RoleWalletStore.get(context) }
    val credentialSetMap by store.credentialSet.collectAsState()
    val credentialSet = credentialSetMap[type] == true
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCredentialDialog by remember { mutableStateOf(false) }
    var showSendDialog by remember { mutableStateOf(false) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    if (showCredentialDialog) {
        CredentialDialog(
            type = type,
            credentialSet = credentialSet,
            onDismiss = { showCredentialDialog = false },
            onSave = { newCredential, confirmCredential, oldCredential ->
                val saved = store.setCredential(type, newCredential, confirmCredential, oldCredential)
                notice(
                    if (saved) "Wallet credential saved (local only)."
                    else "Credential could not be saved — check the current credential and the new one.",
                )
                if (saved) showCredentialDialog = false
            },
        )
    }
    if (showSendDialog) {
        SendCoinsDialog(
            type = type,
            onDismiss = { showSendDialog = false },
            onSend = { receiverId, amountText, credential, receiverWallet ->
                if (store.isPinLocked(type)) {
                    notice(
                        "Too many wrong attempts — this wallet PIN is locked for 15 minutes. " +
                            "Try again later.",
                    )
                    return@SendCoinsDialog
                }
                val error = validateSend(
                    balance = store.balance(type),
                    receiverId = receiverId,
                    amountText = amountText,
                    credentialSet = credentialSet,
                    credentialValid = store.verifyCredential(type, credential),
                )
                when {
                    error == "Not enough coins in this wallet." ->
                        notice("This wallet has no coins yet — balances come from the server.")
                    error != null -> notice(error)
                    else -> {
                        // All local checks passed — the transfer itself is server-side.
                        notice(
                            "Transfer needs the server — nothing was sent. " +
                                "Coins will move after the backend connects.",
                        )
                        showSendDialog = false
                    }
                }
            },
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navGuard.tryNavigate { onBack() } }) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = type.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { navGuard.tryNavigate { showCredentialDialog = true } }) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Wallet credential",
                        tint = VybeDColors.Gold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Text(
                    text = type.subtitle,
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Coins",
                    color = VybeDColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    text = "🪙 ${"%,d".format(store.balance(type))}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Balance comes from the server and appears after the backend connects.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (credentialSet) "Credential set" else "No credential set",
                    color = if (credentialSet) VybeDColors.Gold else VybeDColors.Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    navGuard.tryNavigate {
                        if (!credentialSet) {
                            showCredentialDialog = true
                            notice("Set the wallet credential first.")
                        } else {
                            showSendDialog = true
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Send Coins", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { navGuard.tryNavigate { showCredentialDialog = true } },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (credentialSet) "Change wallet credential" else "Set wallet credential",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Set/change credential dialog — new + confirm, current first when set. */
@Composable
private fun CredentialDialog(
    type: RoleWalletType,
    credentialSet: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }

    fun filterCredential(raw: String): String {
        val filtered = if (type.numericOnly) raw.filter { it.isDigit() } else raw
        return filtered.take(type.maxLength)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (credentialSet) "Change wallet credential" else "Set wallet credential",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                if (credentialSet) {
                    OutlinedTextField(
                        value = current,
                        onValueChange = { current = filterCredential(it) },
                        label = { Text("Current ${type.credentialLabel}", color = VybeDColors.Muted) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (type.numericOnly) KeyboardType.NumberPassword else KeyboardType.Password,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = first,
                    onValueChange = { first = filterCredential(it) },
                    label = { Text(type.credentialLabel, color = VybeDColors.Muted) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (type.numericOnly) KeyboardType.NumberPassword else KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = second,
                    onValueChange = { second = filterCredential(it) },
                    label = { Text("Confirm ${type.credentialLabel}", color = VybeDColors.Muted) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (type.numericOnly) KeyboardType.NumberPassword else KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(first, second, current.ifEmpty { null }) }) {
                Text("Continue", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White)
            }
        },
        containerColor = VybeDColors.PurpleMid,
    )
}

/** Send Coins dialog — receiver, amount, credential (+ receiver wallet for merchants). */
@Composable
private fun SendCoinsDialog(
    type: RoleWalletType,
    onDismiss: () -> Unit,
    onSend: (String, String, String, String) -> Unit,
) {
    var receiver by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var credential by remember { mutableStateOf("") }
    var receiverWallet by remember { mutableStateOf("normal") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Send Coins", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = receiver,
                    onValueChange = { receiver = it },
                    label = { Text("Receiver VybeD ID", color = VybeDColors.Muted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (type == RoleWalletType.MERCHANT) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { receiverWallet = "normal" },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Normal Wallet",
                                color = if (receiverWallet == "normal") VybeDColors.Gold else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { receiverWallet = "coin_seller" },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Seller Wallet",
                                color = if (receiverWallet == "coin_seller") VybeDColors.Gold else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Coin amount", color = VybeDColors.Muted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = credential,
                    onValueChange = { raw ->
                        val filtered = if (type.numericOnly) raw.filter { it.isDigit() } else raw
                        credential = filtered.take(type.maxLength)
                    },
                    label = { Text("Wallet credential", color = VybeDColors.Muted) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (type.numericOnly) KeyboardType.NumberPassword else KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(receiver.trim(), amount.trim(), credential, receiverWallet) }) {
                Text("Send", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White)
            }
        },
        containerColor = VybeDColors.PurpleMid,
    )
}
