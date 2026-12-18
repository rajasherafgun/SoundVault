package expo.modules.musicdownloader

import android.content.Context

// F-Droid distributes the engine together with the app.
internal fun Download.prepareEngine(@Suppress("UNUSED_PARAMETER") context: Context) {
    log("Using the bundled download engine")
}
