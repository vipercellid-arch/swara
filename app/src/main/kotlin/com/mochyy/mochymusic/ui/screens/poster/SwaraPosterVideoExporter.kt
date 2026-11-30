package com.mochyy.mochymusic.ui.screens.poster

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.mochyy.mochymusic.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Helper untuk merender ikon resmi Swara ke Bitmap dan membagikan PNG/MP4 langsung ke IG, TikTok, WA, atau lainnya.
 */
object SwaraShareHelper {
    fun loadSwaraMarkBitmap(context: Context, sizePx: Int = 44): Bitmap? = runCatching {
        val drawable: Drawable = ContextCompat.getDrawable(context, R.drawable.ic_mochy_mark)
            ?: ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
            ?: return@runCatching null
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setTint(android.graphics.Color.WHITE)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        bmp
    }.getOrNull()

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        title: String,
        targetPackages: List<String> = emptyList(),
    ) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
            val baseIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val pm = context.packageManager
            val matchedPkg = targetPackages.firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            }
            if (matchedPkg != null) {
                baseIntent.setPackage(matchedPkg)
                context.startActivity(baseIntent)
            } else {
                context.startActivity(Intent.createChooser(baseIntent, title))
            }
        }
    }

    val INSTAGRAM_PKGS = listOf("com.instagram.android")
    val TIKTOK_PKGS = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
    val WHATSAPP_PKGS = listOf("com.whatsapp", "com.whatsapp.w4b")
}

/**
 * Mengekspor Poster Lagu Swara menjadi video MP4 animasi 4 detik (720×1280 @ 24fps)
 * dengan animasi kartu melayang halus dan kilau bintang berkedip menggunakan MediaCodec + MediaMuxer.
 */
object SwaraPosterVideoExporter {
    suspend fun exportAnimatedMp4(
        context: Context,
        durationSec: Int = 4,
        fps: Int = 24,
        drawFrame: (canvas: Canvas, width: Int, height: Int, progress01: Float) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        val width = 720
        val height = 1280
        val totalFrames = durationSec * fps
        val dir = File(context.cacheDir, "posters").apply { mkdirs() }
        val outFile = File(dir, "swara_poster_${System.currentTimeMillis()}.mp4")

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 4_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()

            fun drain(endOfStream: Boolean) {
                if (endOfStream) codec.signalEndOfInputStream()
                while (true) {
                    val idx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        idx >= 0 -> {
                            val encoded = codec.getOutputBuffer(idx)
                            if (encoded != null && bufferInfo.size > 0 && muxerStarted && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            codec.releaseOutputBuffer(idx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            for (frame in 0 until totalFrames) {
                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawFrame(canvas, width, height, frame.toFloat() / totalFrames.toFloat())
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drain(false)
            }
            drain(true)
            inputSurface.release()
            outFile.takeIf { it.exists() && it.length() > 1024L }
        } catch (_: Throwable) {
            outFile.delete()
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }
}
