package expo.modules.musicdownloader

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

// Only publish paths yt-dlp recorded after conversion and metadata processing.
internal class MusicStore(private val context: Context, private val staging: File) {
    val pending = File(staging, "completed.txt")

    @Suppress("DEPRECATION")
    private val music = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "SoundVault")

    // Paths are relative to Music/SoundVault. Only count finished, nonempty files.
    fun existingFiles(): Set<String> {
        if (Build.VERSION.SDK_INT < 29) {
            return music.walkTopDown().maxDepth(2)
                .filter { it.isFile && it.length() > 0 && it.extension.equals("mp3", true) }
                .map { it.relativeTo(music).path.lowercase() }.toSet()
        }
        val prefix = "${Environment.DIRECTORY_MUSIC}/SoundVault/"
        val audio = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val paths = mutableSetOf<String>()
        context.contentResolver.query(
            audio, arrayOf(MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.DISPLAY_NAME),
            "relative_path LIKE ? AND is_pending = 0 AND _size > 0 AND _display_name LIKE ?",
            arrayOf("$prefix%", "%.mp3"), null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                paths.add((cursor.getString(0).removePrefix(prefix) + cursor.getString(1)).lowercase())
            }
        }
        return paths
    }

    fun publish(): Int {
        if (!pending.exists()) return 0
        var saved = 0
        pending.forEachLine { path ->
            if (publishTrack(path)) saved++
        }
        pending.delete()
        return saved
    }

    fun publishTrack(path: String, onDuplicate: () -> Unit = {}): Boolean {
        val source = File(path).canonicalFile
        require(source.parentFile?.parentFile == staging.canonicalFile &&
            source.extension.equals("mp3", true)) { "Invalid output path" }
        if (!source.exists()) return false
        check(source.length() > 0) { "Empty MP3: ${source.name}" }
        val folder = "SoundVault/${source.parentFile!!.name}"
        val relative = source.relativeTo(staging.canonicalFile).path
        if (relative.lowercase() in existingFiles()) {
            check(source.delete()) { "Unable to clear duplicate staged MP3" }
            onDuplicate()
            return false
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, source.name)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$folder/")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = checkNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)) {
                "Cannot create ${source.name} in Music"
            }
            try {
                checkNotNull(resolver.openOutputStream(uri)).use { output ->
                    source.inputStream().use { it.copyTo(output) }
                }
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                check(resolver.update(uri, values, null, null) == 1)
            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }
        } else {
            @Suppress("DEPRECATION")
            val root = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            val dir = File(root, folder)
            dir.mkdirs()
            val target = File(dir, source.name)
            val temp = File.createTempFile(".soundvault", ".tmp", dir)
            try {
                source.copyTo(temp, overwrite = true)
                check(!target.exists() && temp.renameTo(target)) { "Cannot save $target" }
            } finally {
                temp.delete()
            }
            MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf("audio/mpeg"), null)
        }
        check(source.delete()) { "Unable to clear staged MP3" }
        return true
    }
}
