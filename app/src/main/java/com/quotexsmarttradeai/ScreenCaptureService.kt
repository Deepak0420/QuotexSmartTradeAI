
package com.quotexsmarttradeai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import java.util.concurrent.atomic.AtomicBoolean

class ScreenCaptureService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"

        private const val CHANNEL_ID = "quotex_screen_capture"
        private const val NOTIFICATION_ID = 2001
        private const val TAG = "QuotexScreenCapture"
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    @Volatile
    private var isCleaning = false

    private var lastFrameTime = 0L

    private val isProcessing = AtomicBoolean(false)

    private lateinit var textRecognizer: ChartTextRecognizer

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()

        textRecognizer = ChartTextRecognizer()

        captureThread = HandlerThread(
            "QuotexCaptureThread"
        ).apply {
            start()
        }

        captureHandler = Handler(captureThread!!.looper)
    }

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
            stopCapture()
            return START_NOT_STICKY
        }

        try {
            isCleaning = false
            ChartAnalysisRepository.reset()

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

            projection.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        cleanup(stopProjection = false)
                    }
                },
                captureHandler
            )

            startScreenCapture()

        } catch (e: Exception) {
            Log.e(TAG, "Capture start failed", e)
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
                    "Authorized chart screen reading is active"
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
            { source ->
                processLatestFrame(source)
            },
            captureHandler
        )

        virtualDisplay = projection.createVirtualDisplay(
            "QuotexSmartTradeAI",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            captureHandler
        )
    }

    private fun processLatestFrame(reader: ImageReader) {

        if (isCleaning) return

        val now = SystemClock.elapsedRealtime()

        if (now - lastFrameTime < 1000L) {
            reader.acquireLatestImage()?.close()
            return
        }

        if (!isProcessing.compareAndSet(false, true)) {
            reader.acquireLatestImage()?.close()
            return
        }

        lastFrameTime = now

        var image: Image? = null
        var bitmap: Bitmap? = null

        try {
            image = reader.acquireLatestImage()

            if (image == null) {
                isProcessing.set(false)
                return
            }

            bitmap = imageToBitmap(image)

        } catch (e: Exception) {
            Log.e(TAG, "Frame conversion failed", e)
            isProcessing.set(false)

        } finally {
            image?.close()
        }

        val frameBitmap = bitmap

        if (frameBitmap == null) {
            isProcessing.set(false)
            return
        }

        try {
            textRecognizer.recognize(
                frameBitmap,

                onSuccess = { recognizedText ->

                    try {
                        if (!isCleaning) {
                            val parsedData =
                                ChartDataParser.parse(recognizedText)

                            val quality =
                                ChartDataQualityChecker.check(parsedData)

                            ChartAnalysisRepository.publish(
                                isUsable = quality.isUsable,
                                status = quality.status,
                                reasons = quality.reasons
                            )

                            Log.d(
                                TAG,
                                "OCR analyzed. Usable: ${quality.isUsable}"
                            )
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Chart analysis failed", e)

                        if (!isCleaning) {
                            ChartAnalysisRepository.publish(
                                isUsable = false,
                                status = "WAIT - ANALYSIS ERROR",
                                reasons = listOf(
                                    "Could not analyze recognized chart text"
                                )
                            )
                        }
                    } finally {
                        if (!frameBitmap.isRecycled) {
                            frameBitmap.recycle()
                        }
                        isProcessing.set(false)
                    }
                },

                onError = { exception ->

                    Log.e(TAG, "OCR failed", exception)

                    if (!isCleaning) {
                        ChartAnalysisRepository.publish(
                            isUsable = false,
                            status = "WAIT - OCR ERROR",
                            reasons = listOf(
                                "Could not read the current screen"
                            )
                        )
                    }

                    if (!frameBitmap.isRecycled) {
                        frameBitmap.recycle()
                    }

                    isProcessing.set(false)
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "OCR request failed", e)

            if (!frameBitmap.isRecycled) {
                frameBitmap.recycle()
            }

            isProcessing.set(false)
        }
    }

    private fun imageToBitmap(image: Image): Bitmap {

        val plane = image.planes[0]
        val buffer = plane.buffer

        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride

        val width = image.width
        val height = image.height

        val paddedWidth = rowStride / pixelStride

        val paddedBitmap = Bitmap.createBitmap(
            paddedWidth,
            height,
            Bitmap.Config.ARGB_8888
        )

        buffer.rewind()
        paddedBitmap.copyPixelsFromBuffer(buffer)

        return if (paddedWidth == width) {
            paddedBitmap
        } else {
            val cropped = Bitmap.createBitmap(
                paddedBitmap,
                0,
                0,
                width,
                height
            )

            paddedBitmap.recycle()
            cropped
        }
    }

    private fun stopCapture() {
        cleanup(stopProjection = true)
    }

    private fun cleanup(stopProjection: Boolean) {

        if (isCleaning) return

        isCleaning = true

        ChartAnalysisRepository.reset()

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

        try {
            textRecognizer.close()
        } catch (_: Exception) {
        }

        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null

        super.onDestroy()
    }
}
