package expo.modules.musicdownloader

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import kotlin.concurrent.thread

class DownloadService : Service() {
    companion object {
        private const val CHANNEL = "playlist_downloads"
        private const val NOTIFICATION = 41
        private const val STOP = "expo.modules.musicdownloader.STOP"
        @Volatile internal var current: Download? = null
            private set

        @Synchronized
        internal fun start(context: Context, url: String, quality: String) {
            check(current?.running != true) { "A download is already running" }
            val job = Download(context.applicationContext, url, quality)
            current = job
            try {
                val intent = Intent(context, DownloadService::class.java).putExtra("job", job.id)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
                else context.startService(intent)
            } catch (error: Exception) {
                current = null
                throw error
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var worker: Download? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val manager by lazy { getSystemService(NotificationManager::class.java) }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val job = current
        if (job == null || !job.running) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent?.getStringExtra("job") != job.id) return START_NOT_STICKY
        if (intent.action == STOP) {
            job.cancel()
            return START_NOT_STICKY
        }
        if (worker != null) return START_NOT_STICKY
        worker = job
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(NotificationChannel(
                    CHANNEL, "Playlist downloads", NotificationManager.IMPORTANCE_LOW
                ))
            }
            startForeground(NOTIFICATION, notification(job))
            // Keep the CPU available during network transfers and FFmpeg conversion.
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SoundVault:playlist")
            wakeLock?.acquire(6 * 60 * 60 * 1000L)
            handler.postDelayed(refresh, 1000)
            thread(name = "SoundVaultDownload") {
                val start = SystemClock.elapsedRealtime()
                try {
                    job.run()
                } catch (error: Exception) {
                    if (!job.stopped) job.log("[ERROR] ${error.message}")
                } finally {
                    if (job.stopped) job.log("Stopped. Completed MP3s are saved.")
                    job.log("Elapsed: ${(SystemClock.elapsedRealtime() - start) / 1000}s")
                    handler.post { finishJob(job) }
                }
            }
        } catch (error: Exception) {
            job.log("[ERROR] Cannot start background download: ${error.message}")
            finishJob(job)
        }
        return START_NOT_STICKY
    }

    private fun finishJob(job: Download) {
        if (worker === job) {
            worker = null
            releaseResources()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        job.running = false
    }

    private val refresh = object : Runnable {
        override fun run() {
            val job = worker ?: return
            if (manager.areNotificationsEnabled()) {
                try {
                    manager.notify(NOTIFICATION, notification(job))
                } catch (_: SecurityException) {
                    // Notification permission may be revoked during a transfer.
                }
            }
            handler.postDelayed(this, 1000)
        }
    }

    @Suppress("DEPRECATION")
    private fun notification(job: Download): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL)
                      else Notification.Builder(this)
        val counts = job.counts
        val done = counts.saved + counts.archived
        val total = counts.total
        val title = when {
            job.stopped -> "Stopping download…"
            total > 0 -> "$done/$total done · ${(total - done).coerceAtLeast(0)} pending"
            else -> "Sound Vault · ${job.phase}"
        }
        val percent = job.progress.toInt().coerceIn(0, 100)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            builder.setContentIntent(PendingIntent.getActivity(this, 0, it, flags))
        }
        if (!job.stopped) {
            val stop = Intent(this, DownloadService::class.java).setAction(STOP).putExtra("job", job.id)
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop",
                PendingIntent.getService(this, job.id.hashCode(), stop, flags))
        }
        return builder.setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(if (job.progress < 0) job.phase else "Current track · $percent%")
            .setProgress(if (total > 0) total else 100, if (total > 0) done else percent,
                total == 0 && job.progress < 0)
            .setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setForegroundServiceBehaviorIfSupported()
            .build()
    }

    private fun Notification.Builder.setForegroundServiceBehaviorIfSupported(): Notification.Builder {
        if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return this
    }

    private fun releaseResources() {
        handler.removeCallbacks(refresh)
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        worker?.cancel()
        stopSelf()
    }

    override fun onDestroy() {
        worker?.cancel()
        worker = null
        releaseResources()
        super.onDestroy()
    }
}
