package com.quotexsmarttradeai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

class ScreenCaptureService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"

        private const val CHANNEL_ID = "quotex_screen_capture"
        private const val NOTIFICATION_ID = 2001
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private var isCleaning = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        val resultCode = intent?.getIntExtra(
            EXTRA_RESULT_CODE,
            0
        ) ?: 0

        val resultData = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(
                EXTRA_RESULT_DATA,
                Intent::class.java
            )
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode == 0 || resultData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            isCleaning = false

            createNotificationChannel()
            startCaptureForeground()

            val manager = getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            val projection = manager.getMediaProjection(
                resultCode,
                resultData
            )

            if (projection == null) {
                stopCapture()
                return START_NOT_STICKY
            }

            mediaProjection = projection

            // Register callback BEFORE creating VirtualDisplay.
            projection.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        cleanup(stopProjection = false)
                    }
                },
                mainHandler
            )

            startScreenCapture()

        } catch (e: Exception) {
            stopCapture()
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Quotex Screen Analysis",
                NotificationManager.IMPORTANCE_LOW
            )

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }

    private fun startCaptureForeground() {

        val notification: Notification =
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Quotex SmartTradeAI")
                .setContentText(
                    "Authorized chart screen capture is active"
                )
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .build()

        if (Build.VERSION.SDK_INT >= 29) {

            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )

        } else {
            startForeground(
                NOTIFICATION_ID,
                notification
            )
        }
    }

    private fun startScreenCapture() {

        val projection = mediaProjection ?: return

        val metrics = resources.displayMetrics

        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        if (width <= 0 || height <= 0) {
            stopCapture()
            return
        }

        val reader = ImageReader.newInstance(
            width,
            height,
            PixelFormat.RGBA_8888,
            2
        )

        imageReader = reader

        reader.setOnImageAvailableListener(
            { imageReader ->

                try {
                    val image = imageReader.acquireLatestImage()

                    // A frame has arrived.
                    // OCR will be connected in a later step.
                    image?.close()

                } catch (_: Exception) {
                    // Ignore individual frame errors.
                }

            },
            mainHandler
        )

        virtualDisplay = projection.createVirtualDisplay(
            "QuotexSmartTradeAI",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            mainHandler
        )
    }

    private fun stopCapture() {
        cleanup(stopProjection = true)
    }

    private fun cleanup(stopProjection: Boolean) {

        if (isCleaning) return

        isCleaning = true

        val projection = mediaProjection
        mediaProjection = null

        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }

        virtualDisplay = null

        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Exception) {
        }

        imageReader = null

        if (stopProjection) {
            try {
                projection?.stop()
            } catch (_: Exception) {
            }
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        cleanup(stopProjection = true)
        super.onDestroy()
    }
}
