package com.vybed.app.ui.family

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.me.MeGoldButton
import com.vybed.app.ui.me.MeSubHeader
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Family rename + edit-notice — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): `screens/mine_social_screens.dart`
 * `_notice` (`:1004`), `_nextChangeText` (`:1028`), `_rename` +
 * `_RenameFamilyDialog` (`:1037,1393`):
 * - Notice: leader/manager/admin edits, max 300 chars, saved with
 *   `updateFamilyNotice`.
 * - Rename: the family name and tag can each only be changed once a
 *   month (30 days). Only the leader sees this. The server enforces
 *   the rule; the dialog shows the next-change date from the
 *   last-change timestamps. Only changed fields are sent
 *   (`updateFamilyNameTag`); name and tag must each be at least
 *   2 characters.
 *
 * [onSaveRename] / [onSaveNotice] hand the values back to the
 * coordinator, which calls the API at connect time. No live call is
 * made here.
 */

/** 30 days in millis — Flutter `_nextChangeText` cooldown. */
const val FAMILY_RENAME_COOLDOWN_MILLIS: Long = 30L * 24L * 60L * 60L * 1000L

/** Max notice length — Flutter `_notice` dialog (`maxLength: 300`). */
const val FAMILY_NOTICE_MAX_CHARS: Int = 300

/**
 * Flutter `_nextChangeText` (`mine_social_screens.dart:1028`):
 * "You can change it now" when never changed or the 30 days passed,
 * otherwise "You can change it again on d/M/yyyy".
 */
fun nextChangeText(changedAtMillis: Long, nowMillis: Long): String {
    if (changedAtMillis <= 0L) return "You can change it now"
    val next = changedAtMillis + FAMILY_RENAME_COOLDOWN_MILLIS
    if (nowMillis > next) return "You can change it now"
    val date = SimpleDateFormat("d/M/yyyy", Locale.US).format(Date(next))
    return "You can change it again on $date"
}

/** Flutter `_rename` validation: name and tag at least 2 characters. */
fun isValidFamilyNameTag(value: String): Boolean = value.trim().length >= 2

/** A rename actually changes something (only changed fields are sent). */
fun renameHasChanges(newName: String, newTag: String, currentName: String, currentTag: String): Boolean =
    newName.trim() != currentName || newTag.trim().uppercase() != currentTag

/** Flutter `_rename` error mapping (server error → notice). */
fun renameErrorMessage(error: String): String = when (error) {
    "family_name_change_too_soon" -> "Family name can only be changed once a month"
    "family_tag_change_too_soon" -> "Family tag can only be changed once a month"
    "family_name_or_tag_in_use" -> "That family name or tag is already in use"
    "content_blocked" -> "Family name or tag has a word that is not allowed"
    "family_leader_required" -> "Only the family leader can rename"
    "nothing_to_update" -> "Nothing changed"
    else -> "Could not update family name or tag"
}

/** True when the notice fits the 300-char limit. */
fun isValidFamilyNotice(notice: String): Boolean = notice.length <= FAMILY_NOTICE_MAX_CHARS

@Composable
fun FamilyRenameScreen(
    currentName: String,
    currentTag: String,
    nameChangedAtMillis: Long,
    tagChangedAtMillis: Long,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onSave: (newName: String, newTag: String) -> Unit = { _, _ -> },
) {
    var name by remember { mutableStateOf(currentName) }
    var tag by remember { mutableStateOf(currentTag) }
    val nowMillis = remember { System.currentTimeMillis() }
    val canSave = isValidFamilyNameTag(name) && isValidFamilyNameTag(tag) &&
        renameHasChanges(name, tag, currentName, currentTag)

    BackHandler { onBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Rename family", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Family name and tag can each only be changed once a month.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text(text = "Family name", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VybeDColors.Gold,
                    unfocusedBorderColor = VybeDColors.Muted,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = nextChangeText(nameChangedAtMillis, nowMillis),
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text(text = "Family tag", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = tag,
                onValueChange = { tag = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VybeDColors.Gold,
                    unfocusedBorderColor = VybeDColors.Muted,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = nextChangeText(tagChangedAtMillis, nowMillis),
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(20.dp))

            MeGoldButton(
                text = "Save",
                enabled = canSave,
                onClick = {
                    navGuard.tryNavigate {
                        onSave(name.trim(), tag.trim().uppercase())
                    }
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** Edit-notice screen — Flutter `_notice` (`mine_social_screens.dart:1004`). */
@Composable
fun FamilyNoticeEditScreen(
    currentNotice: String,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onSave: (String) -> Unit = {},
) {
    var notice by remember { mutableStateOf(currentNotice) }

    BackHandler { onBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Family notice", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = notice,
                onValueChange = { if (it.length <= FAMILY_NOTICE_MAX_CHARS) notice = it },
                placeholder = { Text("Family notice", color = VybeDColors.Muted) },
                singleLine = false,
                minLines = 4,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VybeDColors.Gold,
                    unfocusedBorderColor = VybeDColors.Muted,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${notice.length}/$FAMILY_NOTICE_MAX_CHARS",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(20.dp))

            MeGoldButton(
                text = "Save",
                enabled = isValidFamilyNotice(notice),
                onClick = {
                    navGuard.tryNavigate { onSave(notice.trim()) }
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
