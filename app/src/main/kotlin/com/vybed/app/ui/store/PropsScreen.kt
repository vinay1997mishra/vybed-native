package com.vybed.app.ui.store

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.me.MeLocalNote
import com.vybed.app.ui.me.MeRow
import com.vybed.app.ui.me.MeSectionLabel
import com.vybed.app.ui.me.MeSubHeader
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * Props bag (Batch 2 part 4, NEW file, LOCAL ONLY).
 *
 * Flutter parity (`screens/settings_function_screens.dart:488`,
 * `PropsScreen`, verified read-only): the owned cosmetics list —
 * each owned item shows its name + kind + remaining time, with
 * "Using" when it is the active item of its kind and a "Use" button
 * that equips it. A shop shortcut opens the store. Empty state when
 * nothing is owned yet.
 *
 * Local only: ownership/equip ride the existing [CosmeticsStore]
 * (same store the Shop and the room entry effects read); nothing
 * is bought or sent here — buying happens in the Shop, gifting in
 * the item detail.
 */

/** Button label for a props row: equipped → "Using", expired → "Expired", else "Use". */
fun propsEquipLabel(isEquipped: Boolean, isExpired: Boolean): String = when {
    isEquipped -> "Using"
    isExpired -> "Expired"
    else -> "Use"
}

@Composable
fun PropsScreen(store: CosmeticsStore, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val owned by store.owned.collectAsState()
    val equipped by store.equipped.collectAsState()
    val now = System.currentTimeMillis()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Props bag", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            MeLocalNote("Your owned cosmetics — tap Use to equip one per kind. Stored only on this phone.")
            Spacer(modifier = Modifier.height(16.dp))

            if (owned.isEmpty()) {
                Text(
                    "No props yet — visit the Shop to get your first cosmetic.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            } else {
                MeSectionLabel("Owned props (${owned.size})")
                Spacer(modifier = Modifier.height(8.dp))
                owned.forEach { ownedItem ->
                    val item = StoreCatalog.itemById(ownedItem.itemId)
                    val name = item?.name ?: ownedItem.itemId
                    val kind = item?.kind ?: "cosmetic"
                    val expired = ownedItem.isExpired(now)
                    val isEquipped = equipped[kind] == ownedItem.itemId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 12.dp, horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                name,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "$kind • " + cosmeticRemainingText(ownedItem.expiresAtMillis, now),
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val label = propsEquipLabel(isEquipped, expired)
                        Text(
                            text = label,
                            color = if (isEquipped) VybeDColors.Gold else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isEquipped) VybeDColors.Gold.copy(alpha = 0.18f)
                                    else VybeDColors.PurpleLight,
                                )
                                .clickable(enabled = !isEquipped && !expired) {
                                    navGuard.tryNavigate {
                                        val target = item
                                        if (target != null && store.equip(target)) {
                                            notice("$name equipped (local only).")
                                        } else {
                                            notice("Could not equip $name.")
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            MeRow(
                title = "Shop",
                subtitle = "Get more cosmetics",
                onClick = { navGuard.tryNavigate { onBack() } },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
