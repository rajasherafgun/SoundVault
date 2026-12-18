package expo.modules.musicdownloader

import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class MusicDownloaderModule : Module() {
    override fun definition() = ModuleDefinition {
        Name("MusicDownloader")

        Function("startDownload") { url: String, quality: String ->
            val context = checkNotNull(appContext.reactContext)
            require(url.startsWith("https://", true) || url.startsWith("http://", true))
            require(quality in listOf("128", "192", "320"))
            DownloadService.start(context, url, quality)
        }

        Function("stopDownload") {
            DownloadService.current?.cancel()
            Unit
        }

        Function("getStatus") { since: Int ->
            DownloadService.current?.status(since)
        }
    }
}
