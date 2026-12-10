package com.vybed.app.ui.party

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * Welcome page — Phase 3 part A (LOCAL ONLY, no backend).
 *
 * Dart reference (read-only): `home_shell.dart` `_WelcomeInfoPage` —
 * logo, "WELCOME TO VYBED", "Voice • Chat • Vibe", "Your community
 * starts here" panel. The native page keeps that content and adds the
 * OFFICIAL theme lines (PLAN.md / official room theme, Mr. Wrong,
 * 2026-12-06): "Welcome to the VybeD Family" + "Where Voices Connect •
 * Meet New Friends".
 *
 * The header is purple-gold with the black-dragon launcher logo in a
 * gold ring (the official dragon logo — same asset as the app icon).
 * "Enter Party" returns to Party; back (header or system) does the same.
 */
@Composable
fun WelcomeScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
    onEnterParty: () -> Unit,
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

            // ---- Dragon logo in a gold ring ----
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(VybeDColors.PurpleLight, VybeDColors.PurpleDeep),
                        ),
                    )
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
                        .size(88.dp)
                        .clip(CircleShape),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "WELCOME TO VYBED",
                color = VybeDColors.Gold,
                fontSize = 23.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Voice • Chat • Vibe",
                color = VybeDColors.Cream,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(22.dp))

            // ---- Official theme lines ----
            Text(
                text = "Welcome to the VybeD Family",
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Where Voices Connect • Meet New Friends",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(22.dp))

            // ---- Intro panel ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(16.dp),
            ) {
                Text(
                    text = "Your community starts here",
                    color = Color(0xFFB1A6FF),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Join live voice rooms, chat with people, and " +
                        "discover new communities on VybeD.",
                    color = VybeDColors.Cream,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            }
            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { navGuard.tryNavigate { onEnterParty() } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text("Enter Party", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
