package com.shenlong.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import java.io.InputStream
import java.net.URL

/**
 * Fondo del launcher: degradado (ventana), imagen fija o video en bucle sin audio.
 * Orden de capas: imagen -> video -> capa oscura.
 */
class BackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs), TextureView.SurfaceTextureListener {

    private val image = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        visibility = View.GONE
    }
    private val texture = TextureView(context).apply { alpha = 0f }
    private val dimView = View(context).apply {
        setBackgroundColor(Color.BLACK)
        alpha = 0f
    }

    private val main = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var surface: Surface? = null
    private var mode = Prefs.BG_DEFAULT
    private var source: String? = null
    private var active = false
    private var videoW = 0
    private var videoH = 0
    private var token = 0
    private var failed = false

    init {
        val lp = { LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) }
        addView(image, lp())
        addView(texture, lp())
        addView(dimView, lp())
        texture.surfaceTextureListener = this
    }

    private var blurred = false

    /** Desenfoca el fondo (Android 12+) mientras está abierto el cajón de apps. */
    fun setBlur(on: Boolean) {
        if (on == blurred) return
        blurred = on
        if (Build.VERSION.SDK_INT >= 31) {
            setRenderEffect(if (on) RenderEffect.createBlurEffect(26f, 26f, Shader.TileMode.CLAMP) else null)
        }
    }

    fun setDim(percent: Int) {
        dimView.alpha = percent.coerceIn(0, 90) / 100f
    }

    /** Aplica el tipo de fondo. Seguro de llamar muchas veces. */
    fun apply(newMode: Int, newSource: String?) {
        val changed = newMode != mode || newSource != source
        mode = newMode
        source = newSource
        if (changed) failed = false
        if (!changed && (failed || player != null || image.visibility == View.VISIBLE)) return

        token++
        releasePlayer()
        val src = newSource
        when {
            newMode == Prefs.BG_IMAGE && src != null -> loadImage(src, token)
            newMode == Prefs.BG_VIDEO && src != null -> {
                image.visibility = View.GONE
                image.setImageDrawable(null)
                if (active) startVideo()
            }
            else -> showDefault()
        }
    }

    /** Llamar en onResume de la actividad. */
    fun resume() {
        active = true
        if (mode == Prefs.BG_VIDEO && source != null && player == null && !failed) startVideo()
    }

    /** Llamar en onPause: libera el decodificador para no gastar recursos en TV boxes. */
    fun pause() {
        active = false
        releasePlayer()
    }

    // ---------- Imagen ----------

    private fun loadImage(src: String, myToken: Int) {
        Thread {
            val bmp: Bitmap? = try { decode(src) } catch (_: Throwable) { null }
            main.post {
                if (myToken != token) return@post
                if (bmp != null) {
                    texture.alpha = 0f
                    image.setImageBitmap(bmp)
                    image.visibility = View.VISIBLE
                } else {
                    failed = true
                    showDefault()
                    Toast.makeText(context, R.string.video_error, Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun openStream(rawSrc: String): InputStream {
        val src = Builtin.resolve(context, rawSrc)
        return if (src.startsWith("http://") || src.startsWith("https://")) {
            val c = URL(src).openConnection()
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.getInputStream()
        } else {
            context.contentResolver.openInputStream(Uri.parse(src))
                ?: throw IllegalStateException("No stream")
        }
    }

    private fun decode(src: String): Bitmap? {
        val dm = resources.displayMetrics
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(src).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= dm.widthPixels &&
            bounds.outHeight / (sample * 2) >= dm.heightPixels
        ) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565 // menos RAM en dispositivos modestos
        }
        return openStream(src).use { BitmapFactory.decodeStream(it, null, opts) }
    }

    // ---------- Video ----------

    private fun startVideo() {
        val src = source?.let { Builtin.resolve(context, it) } ?: return
        val s = surface ?: return // se reintenta en onSurfaceTextureAvailable
        releasePlayer()
        try {
            // ExoPlayer maneja el bucle por software: funciona en proyectores/TV boxes donde
            // el MediaPlayer del sistema ignora isLooping y se congela al terminar.
            val p = ExoPlayer.Builder(context).build()
            p.setVideoSurface(s)
            p.volume = 0f
            p.repeatMode = Player.REPEAT_MODE_ONE
            p.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    videoW = (videoSize.width * videoSize.pixelWidthHeightRatio).toInt()
                    videoH = videoSize.height
                    fitCenterCrop()
                }

                override fun onRenderedFirstFrame() {
                    if (player === p) texture.alpha = 1f
                }

                override fun onPlayerError(error: PlaybackException) {
                    main.post {
                        if (player !== p) return@post
                        failed = true
                        releasePlayer()
                        showDefault()
                        Toast.makeText(context, R.string.video_error, Toast.LENGTH_SHORT).show()
                    }
                }
            })
            p.setMediaItem(MediaItem.fromUri(Uri.parse(src)))
            p.playWhenReady = true
            p.prepare()
            player = p
        } catch (_: Exception) {
            failed = true
            releasePlayer()
            showDefault()
            Toast.makeText(context, R.string.video_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun releasePlayer() {
        player?.let {
            try { it.release() } catch (_: Exception) {}
        }
        player = null
        texture.alpha = 0f
    }

    /** El video llena toda la pantalla recortando (como "centerCrop"). */
    private fun fitCenterCrop() {
        val vw = texture.width.toFloat()
        val vh = texture.height.toFloat()
        if (vw == 0f || vh == 0f || videoW == 0 || videoH == 0) return
        val scale = maxOf(vw / videoW, vh / videoH)
        val m = Matrix()
        m.setScale(videoW * scale / vw, videoH * scale / vh, vw / 2f, vh / 2f)
        texture.setTransform(m)
    }

    private fun showDefault() {
        image.setImageDrawable(null)
        image.visibility = View.GONE
        texture.alpha = 0f
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fitCenterCrop()
    }

    // Con Compose esta vista se crea DESPUÉS de onResume(), así que no basta con que la actividad
    // llame a resume(): la vista se activa sola cuando su ventana está visible.
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (windowVisibility == View.VISIBLE) resume()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) resume() else pause()
    }

    override fun onDetachedFromWindow() {
        active = false
        releasePlayer()
        super.onDetachedFromWindow()
    }

    // ---------- TextureView.SurfaceTextureListener ----------

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
        surface = Surface(st)
        if (active && mode == Prefs.BG_VIDEO && source != null) startVideo()
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
        fitCenterCrop()
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        releasePlayer()
        surface?.release()
        surface = null
        return true
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
}
