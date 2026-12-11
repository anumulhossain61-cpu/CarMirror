package com.example.carmirror

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

class ScreenStreamService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var serverSocket: ServerSocket? = null
    private val isRunning = AtomicBoolean(false)

    private val streamWidth = 800
    private val streamHeight = 480
    private val port = 8888

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()

        val resultCode = intent?.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = intent?.getParcelableExtra<Intent>("DATA")

        if (resultCode == Activity.RESULT_OK && data != null) {
            val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjection = projectionManager.getMediaProjection(resultCode, data)
            isRunning.set(true)
            startServerThread()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundNotification() {
        val channelId = "carmirror_stream"
        val channel = NotificationChannel(channelId, "CarMirror Stream", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("CarMirror Active")
            .setContentText("Streaming screen to car bridge on port $port")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()

        startForeground(1, notification)
    }

    private fun startServerThread() {
        Thread {
            try {
                serverSocket = ServerSocket(port)
                while (isRunning.get()) {
                    val client = serverSocket?.accept() ?: break
                    handleClient(client)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    private fun handleClient(socket: Socket) {
        val outputStream = DataOutputStream(socket.getOutputStream())
        val inputStream = DataInputStream(socket.getInputStream())

        Thread {
            try {
                while (isRunning.get() && !socket.isClosed) {
                    val cmd = inputStream.readUTF()
                    val parts = cmd.split(":")
                    if (parts[0] == "TAP") {
                        val coords = parts[1].split(",")
                        TouchInjectionService.instance?.injectTap(coords[0].toFloat(), coords[1].toFloat())
                    } else if (parts[0] == "SWIPE") {
                        val coords = parts[1].split(",")
                        TouchInjectionService.instance?.injectSwipe(
                            coords[0].toFloat(), coords[1].toFloat(),
                            coords[2].toFloat(), coords[3].toFloat()
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()

        val handlerThread = HandlerThread("ScreenCapture").apply { start() }
        val handler = Handler(handlerThread.looper)

        imageReader = ImageReader.newInstance(streamWidth, streamHeight, PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "CarMirrorDisplay",
            streamWidth, streamHeight, 160,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, handler
        )

        var lastFrameTime = 0L
        imageReader?.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            val now = System.currentTimeMillis()
            if (now - lastFrameTime < 33) {
                image.close()
                return@setOnImageAvailableListener
            }
            lastFrameTime = now

            try {
                val plane = image.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * streamWidth

                val bitmap = Bitmap.createBitmap(
                    streamWidth + rowPadding / pixelStride,
                    streamHeight,
                    Bitmap.Config.ARGB_8888
                )
                bitmap.copyPixelsFromBuffer(buffer)
                val cropped = Bitmap.createBitmap(bitmap, 0, 0, streamWidth, streamHeight)

                val baos = ByteArrayOutputStream()
                cropped.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                val jpegBytes = baos.toByteArray()

                synchronized(outputStream) {
                    outputStream.writeInt(jpegBytes.size)
                    outputStream.write(jpegBytes)
                    outputStream.flush()
                }
                bitmap.recycle()
                cropped.recycle()
            } catch (e: Exception) {
            } finally {
                image.close()
            }
        }, handler)
    }

    override fun onDestroy() {
        isRunning.set(false)
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection?.stop()
        serverSocket?.close()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
