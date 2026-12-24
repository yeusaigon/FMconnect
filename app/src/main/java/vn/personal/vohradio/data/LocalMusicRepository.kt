package vn.personal.vohradio.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.text.Collator
import java.util.Locale

class LocalMusicRepository(private val context: Context) {

    fun hasAudioPermission(): Boolean {
        val perm = requiredPermission()
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun scanTracks(): List<LocalTrack> {
        if (!hasAudioPermission()) return emptyList()
        val collator = Collator.getInstance(Locale("vi", "VN"))
        return scanMediaStore().sortedWith(Comparator { a, b -> collator.compare(a.title, b.title) })
    }

    /** Auto-scan whole device via MediaStore, strictly keeping music files >= 3 minutes */
    private fun scanMediaStore(): List<LocalTrack> {
        val result = mutableListOf<LocalTrack>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID
        )
        val selection = buildString {
            append("${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                append(" AND ${MediaStore.Audio.Media.IS_PENDING} = 0")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                append(" AND ${MediaStore.Audio.Media.IS_TRASHED} = 0")
            }
        }
        val selectionArgs = arrayOf(LocalTrack.MIN_DURATION_MS.toString())
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val dur = cursor.getLong(durCol)
                    if (dur < LocalTrack.MIN_DURATION_MS) continue
                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                    val cleanArtist = if (rawArtist.isEmpty() || rawArtist == "<unknown>") "Không rõ ca sĩ" else rawArtist
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val albumId = cursor.getLong(albumCol)
                    val artUri = if (albumId > 0) ContentUris.withAppendedId(albumArtBase, albumId).toString() else null

                    result.add(
                        LocalTrack(
                            id = "local_$id",
                            title = rawTitle.ifEmpty { "Bài hát $id" },
                            artist = cleanArtist,
                            durationMs = dur,
                            uriString = contentUri.toString(),
                            albumArtUri = artUri
                        )
                    )
                }
            }
        } catch (_: Exception) { }
        return result
    }
}
