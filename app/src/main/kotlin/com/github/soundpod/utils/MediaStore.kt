package com.github.soundpod.utils

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import com.github.soundpod.models.Song

data class MediaStoreSongsResult(
    val songs: List<Song>,
    val excludedSongIds: List<String>
)

fun Context.queryMediaStoreSongs(): List<Song> = queryMediaStoreSongsResult().songs

fun Context.queryMediaStoreSongsResult(): MediaStoreSongsResult {
    val songs = mutableListOf<Song>()
    val excludedSongIds = mutableListOf<String>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    val projection = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.TITLE)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.ALBUM)
        add(MediaStore.Audio.Media.DURATION)
        add(MediaStore.Audio.Media.ALBUM_ID)
        add(MediaStore.Audio.Media.DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
    }.toTypedArray()

    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

    contentResolver.query(
        collection,
        projection,
        selection,
        null,
        sortOrder
    )?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            -1
        }

        while (cursor.moveToNext()) {
            val id = cursor.getLong(idColumn)
            val title = cursor.getString(titleColumn)
            val artist = cursor.getString(artistColumn)
            val duration = cursor.getLong(durationColumn)
            val albumId = cursor.getLong(albumIdColumn)
            val displayName = cursor.getString(displayNameColumn)
            val relativePath = relativePathColumn
                .takeIf { it >= 0 }
                ?.let(cursor::getString)

            val contentUri = ContentUris.withAppendedId(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                id
            )

            if (isExcludedLocalAudio(title, displayName, relativePath)) {
                excludedSongIds += contentUri.toString()
                continue
            }

            val artworkUri = ContentUris.withAppendedId(
                "content://media/external/audio/albumart".toUri(),
                albumId
            )

            songs.add(
                Song(
                    id = contentUri.toString(),
                    title = title,
                    artistsText = artist,
                    durationText = formatAsDuration(duration),
                    thumbnailUrl = artworkUri.toString()
                )
            )
        }
    }
    return MediaStoreSongsResult(
        songs = songs,
        excludedSongIds = excludedSongIds
    )
}

private fun isExcludedLocalAudio(
    title: String?,
    displayName: String?,
    relativePath: String?
): Boolean {
    val startsWithAud = listOfNotNull(title, displayName)
        .any { it.trimStart().startsWith("AUD", ignoreCase = true) }

    val isWhatsAppAudio = relativePath
        ?.replace('\\', '/')
        ?.let { path ->
            path.contains("WhatsApp/", ignoreCase = true) ||
                    path.contains("WhatsApp Audio", ignoreCase = true) ||
                    path.contains("WhatsApp Voice Notes", ignoreCase = true) ||
                    path.contains("WhatsApp Business", ignoreCase = true)
        } == true

    return startsWithAud || isWhatsAppAudio
}
