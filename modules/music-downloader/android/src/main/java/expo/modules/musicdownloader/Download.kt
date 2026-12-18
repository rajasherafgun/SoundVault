package expo.modules.musicdownloader

import android.content.Context
import android.os.Environment
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.ffmpeg.FFmpeg
import java.io.File

internal class Download(private val context: Context, val url: String, val quality: String) {
    data class Counts(val saved: Int, val archived: Int, val total: Int)
    val id = java.util.UUID.randomUUID().toString()
    @Volatile var stopped = false
    @Volatile var running = true
    @Volatile var counts = Counts(0, 0, 0)
    @Volatile var progress = -1f
    @Volatile var eta = -1L
    @Volatile var phase = "Preparing download…"
    private val filename = "%(playlist_title)s/%(playlist_index)03d - %(title)s"
    private val messages = ArrayDeque<String>()
    private var sequence = 0

    @Synchronized
    fun status(since: Int): Map<String, Any> {
        val c = counts
        return mapOf("running" to running, "stopped" to stopped, "url" to url,
            "quality" to quality, "progress" to progress, "eta" to eta.toDouble(),
            "saved" to c.saved, "archived" to c.archived, "total" to c.total,
            "sequence" to sequence, "messages" to messages.takeLast((sequence - since).coerceIn(0, messages.size)))
    }

    @Synchronized
    fun cancel() {
        if (stopped || !running) return
        stopped = true
        kotlin.concurrent.thread(name = "SoundVaultStop") {
            while (running) {
                if (YoutubeDL.destroyProcessById(id)) break
                Thread.sleep(100)
            }
        }
    }

    fun run() {
        if (stopped) return
        log("Initializing download engine…")
        try {
            YoutubeDL.init(context)
            FFmpeg.init(context)
        } catch (error: LinkageError) {
            throw IllegalStateException("Downloader initialization failed: ${error.cause ?: error}", error)
        }
        if (stopped) return
        val version = YoutubeDL.execute(YoutubeDLRequest(emptyList<String>()).addOption("--version"),
            processId = id, redirectErrorStream = false, callback = null).out.trim()
        log("yt-dlp version: $version")
        if (stopped) return
        phase = "Checking for updates…"
        try {
            val result = YoutubeDL.updateYoutubeDL(context, YoutubeDL.UpdateChannel.NIGHTLY)
            log("Update result: $result")
        } catch (_: Exception) {
            log("[WARN] Update unavailable. Using the installed engine.")
        }
        if (stopped) return
        val saved = download(this, url, quality)
        log("Saved $saved new MP3(s) to Music/SoundVault")
    }

    // Rebuild the skip list from files still present, rather than stale download history.
    private fun prepareArchive(job: Download, url: String, store: MusicStore, archive: File) {
        archive.writeText("")
        val existing = store.existingFiles()
        if (existing.isEmpty() || job.stopped) return
        phase = "Checking saved tracks…"
        log("Checking Music/SoundVault for existing MP3s…")
        val scan = YoutubeDLRequest(url)
        scan.addOption("--flat-playlist")
        scan.addOption("--simulate")
        scan.addOption("--yes-playlist")
        scan.addOption("--windows-filenames")
        scan.addOption("--ignore-errors")
        scan.addOption("-o", "$filename.mp3")
        scan.addOption("--print", "%(extractor_key,ie_key)s %(id)s\t%(filename)s")
        val matches = mutableSetOf<String>()
        try {
            YoutubeDL.execute(scan, processId = job.id, redirectErrorStream = false,
                callback = { _, _, line ->
                    val key = line.substringBefore('\t')
                    val name = line.substringAfter('\t', "").lowercase()
                    if (name in existing && key.matches(Regex("""[\w:.-]+ \S+"""))) {
                        matches.add(key.substringBefore(' ').lowercase() + " " + key.substringAfter(' '))
                    }
                })
        } catch (error: Exception) {
            if (!job.stopped) log("[WARN] Incomplete playlist scan. Checking files again before saving.")
        }
        archive.bufferedWriter().use { writer ->
            matches.forEach { writer.appendLine(it) }
        }
    }

    private fun download(job: Download, url: String, quality: String): Int {

        require(url.startsWith("https://", true) || url.startsWith("http://", true))

        require(quality in listOf("128", "192", "320")) {
            "Invalid audio quality"
        }


        val musicDirectory =
            context.getExternalFilesDir(
                Environment.DIRECTORY_MUSIC
            ) ?: context.filesDir

        val outputDirectory = File(
            musicDirectory,
            "SoundVault"
        )

        outputDirectory.mkdirs()

        val store = MusicStore(context, outputDirectory)
        val recovered = store.publish()
        if (recovered > 0) log("Recovered $recovered previously completed MP3(s)")
        var saved = 0
        var archived = 0
        var total = 0
        val playlist = Regex("""^\[.+?] Playlist .*: Downloading (\d+) items(?: of \d+)?$""")
        val track = Regex("""^\[(?:\d+|NA)/(\d+)] """)
        fun reportCounts() {
            counts = Counts(saved, archived, total)
            progress = -1f
            eta = -1
        }
        log("Output: Music/SoundVault")
        log("Audio quality: $quality kbps")
        log("Starting download...")

        val request = YoutubeDLRequest(url)

        request.addOption("-f", "bestaudio/best")
        request.addOption("-x")
        request.addOption("--audio-format", "mp3")
        request.addOption("--audio-quality", "${quality}K")
        request.addOption("--yes-playlist")
        request.addOption("--embed-metadata")
        request.addOption("--newline")
        request.addOption("--no-colors")
        request.addOption("--socket-timeout", "30")
        request.addOption("--retries", "3")
        request.addOption("--fragment-retries", "3")
        request.addOption("--ignore-errors")
        request.addOption("--no-simulate")
        request.addOption("--progress")
        // --print otherwise suppresses the playlist size and archive skips.
        request.addOption("--no-quiet")
        request.addOption("--print", "before_dl:[%(playlist_index)s/%(playlist_count)s] %(title)s")
        // Keep the journal for recovery. Only drain it once yt-dlp stops appending.
        val ready = "SoundVault-${java.util.UUID.randomUUID()}:"
        request.addCommands(listOf(
            "--print", "after_move:$ready%(filepath)s",
            "--print-to-file", "after_move:%(filepath)s", store.pending.absolutePath
        ))
        request.addOption("--windows-filenames")

        val archive = File(outputDirectory, "current-playlist.txt")
        prepareArchive(job, url, store, archive)
        if (job.stopped) return 0
        phase = "Downloading playlist…"
        request.addOption("--download-archive", archive.absolutePath)
        request.addOption("-o", "${outputDirectory.absolutePath}/$filename.%(ext)s")

        var failure: Exception? = null
        var trackError = false
        try {
            YoutubeDL.execute(
                request,
                processId = job.id,
                redirectErrorStream = true,
                callback = output@{ progress, eta, line ->
                    if (line.startsWith(ready)) {
                        val path = line.removePrefix(ready)
                        try {
                            val published = store.publishTrack(path) {
                                archived++
                                reportCounts()
                                log("Already saved: ${File(path).name}")
                            }
                            if (published) {
                                saved++
                                reportCounts()
                                log("Saved to Music/SoundVault: ${File(path).name}")
                            }
                        } catch (error: Exception) {
                            // Keep reading stdout so a storage error cannot stall the playlist.
                            log("[WARN] Will retry saving ${File(path).name}: ${error.message}")
                        }
                        return@output
                    }

                    val count = if (total == 0) {
                        (playlist.find(line) ?: track.find(line))?.groupValues?.get(1)?.toIntOrNull()
                    } else null
                    if (count != null) {
                        total = count
                        reportCounts()
                    }
                    if (line.startsWith("[download]") && line.endsWith("has already been recorded in the archive")) {
                        archived++
                        reportCounts()
                    }
                    if (line.startsWith("[download]") && line.contains('%')) {
                        this.progress = progress
                        this.eta = eta
                    }

                    if (line.isNotBlank()) {
                        if (line.startsWith("ERROR:")) trackError = true
                        log(line)
                    }
                }
            )

        } catch (error: Exception) {
            failure = error
        }
        saved += store.publish()
        reportCounts()
        check(job.stopped || (failure == null && !trackError)) {
            "Playlist finished with errors. Saved $saved MP3(s) to Music/SoundVault. " +
                failure?.message.orEmpty()
        }
        return saved
    }

    @Synchronized
    fun log(message: String) {
        android.util.Log.i("SoundVault", message)
        val line = "${java.util.Date()} | $message"
        if (messages.size >= 200) messages.removeFirst()
        messages.addLast(line)
        sequence++
        runCatching {
            val file = File(context.filesDir, "download.log")
            if (file.length() > 2_000_000) file.renameTo(File(context.filesDir, "download.previous.log"))
            file.appendText("$line\n")
        }
    }
}
