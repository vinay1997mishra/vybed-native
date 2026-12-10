package com.vybed.app.ui.party

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.R
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * Official information page — Phase 3 part A (LOCAL ONLY, no backend).
 *
 * Dart reference (read-only): `home_shell.dart` `_OfficialInfoPage` —
 * logo, "VYBED OFFICIALS", "Verified official contact details will
 * appear here.", two placeholder rows (Official Contact Number /
 * Official ID Number, both "Coming soon") and the note that no official
 * contact details are published on this page yet.
 *
 * NO real phone number or ID is shown here — exactly like Flutter,
 * both rows are "Coming soon" placeholders. Back (header or system)
 * returns to Party.
 */
@Composable
fun OfficialInfoScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
) {
    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- Header: back ----
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopStart,
            ) {
                IconButton(
                    onClick = ::goBack,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
            }

            // ---- Logo ----
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.PurpleFallback)
                    .border(2.dp, VybeDColors.Gold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    // NOTE: do NOT use R.mipmap.ic_launcher here —
                    // on API 26+ it resolves to the <adaptive-icon>
                    // XML in mipmap-anydpi-v26, and painterResource
                    // only supports VectorDrawables and raster assets,
                    // so the screen crashed on open
                    // (IllegalArgumentException, retest-5 2026-12-10).
                    // The foreground layer is a plain PNG, so it loads.
                    painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                    contentDescription = "VybeD logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "VYBED OFFICIALS",
                color = Color(0xFFB1A6FF),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Verified official contact details will appear here.",
                color = VybeDColors.Cream,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
            )
            Spacer(modifier = Modifier.height(20.dp))

            OfficialDetailRow(
                icon = Icons.Default.Call,
                label = "Official Contact Number",
            )
            Spacer(modifier = Modifier.height(10.dp))
            OfficialDetailRow(
                icon = Icons.Default.Badge,
                label = "Official ID Number",
            )
            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Official number and ID details will be added " +
                        "later. No official contact details are published " +
                        "on this page yet.",
                    color = Color(0xFFB7C2E8),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun OfficialDetailRow(icon: ImageVector, label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(VybeDColors.Gold.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                color = VybeDColors.Cream,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Coming soon",
                color = VybeDColors.Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
