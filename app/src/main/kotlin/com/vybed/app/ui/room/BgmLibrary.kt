package com.vybed.app.ui.room

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat

/**
 * Local song library — Phase 8 follow-up (BGM gaps).
 *
 * Flutter parity (`lib/services/ktv_service.dart` / BGM player): ALL local
 * phone songs via MediaStore. [queryLocalSongs] reads the phone's audio
 * library (music only, title-sorted) and returns real songs with real
 * content URIs for the Media3 player. [formatDurationMs] is the pure
 * mm:ss formatter, unit-tested.
 *
 * Permission: Android 13+ needs READ_MEDIA_AUDIO, older versions need
 * READ_EXTERNAL_STORAGE (both are already in the manifest). When the
 * permission is denied the panel shows a hint + a file-picker fallback
 * (pick one audio file), mirroring Flutter.
 */

/** The audio permission this device needs (API 33+ vs older). */
fun audioPermissionName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        android.Manifest.permission.READ_MEDIA_AUDIO
    } else {
        android.Manifest.permission.READ_EXTERNAL_STORAGE
    }

/** True when the app may read the phone's audio library. */
fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, audioPermissionName()) ==
        PackageManager.PERMISSION_GRANTED

/** Pure mm:ss formatter for a duration in millis (negative → "0:00"). */
fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

/**
 * All music on this phone, title-sorted. Returns an empty list when the
 * permission is missing or the query fails — never throws.
 */
fun queryLocalSongs(context: Context): List<BgmSong> {
    val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION,
    )
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"
    val out = mutableListOf<BgmSong>()
    runCatching {
        context.contentResolver.query(uri, projection, selection, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol)?.trim().orEmpty().ifEmpty { "Unknown" }
                val artist = cursor.getString(artistCol)?.trim().orEmpty().ifEmpty { "Unknown artist" }
                val durationMs = cursor.getLong(durationCol)
                out += BgmSong(
                    title = title,
                    singer = artist,
                    duration = formatDurationMs(durationMs),
                    uri = ContentUris.withAppendedId(uri, id).toString(),
                )
            }
        }
    }
    return out
}
