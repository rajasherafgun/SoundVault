package expo.modules.musicdownloader

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL

internal fun Download.prepareEngine(context: Context) {
    phase = "Checking for updates…"
    try {
        val result = YoutubeDL.updateYoutubeDL(context, YoutubeDL.UpdateChannel.NIGHTLY)
        log("Update result: $result")
    } catch (_: Exception) {
        log("[WARN] Update unavailable. Using the installed engine.")
    }
}
