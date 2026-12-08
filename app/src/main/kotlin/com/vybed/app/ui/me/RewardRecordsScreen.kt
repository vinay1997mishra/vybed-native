package com.vybed.app.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * Reward Records — LOCAL ONLY (Phase 4, page 4 of 4).
 *
 * History of rewards: weekly sign-in, daily reward, VIP daily reward,
 * welcome pack, invite rewards. Records are seeded as local placeholders
 * (labelled "local") and every local claim (VIP daily, ID level reward)
 * appends a real record here. Each row shows date + amount.
 * No backend.
 */
@Composable
fun RewardRecordsScreen(navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val records = remember { store.rewardRecords().reversed() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Reward Records", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            MeLocalNote("Local records on this phone — seeded entries are placeholders.")
            Spacer(modifier = Modifier.height(12.dp))
            if (records.isEmpty()) {
                Text("No reward records yet.", color = VybeDColors.Muted, fontSize = 13.sp)
            } else {
                for (record in records) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 12.dp, horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(record.date, color = VybeDColors.Muted, fontSize = 12.sp)
                        }
                        Text(
                            record.amount,
                            color = VybeDColors.Gold,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
