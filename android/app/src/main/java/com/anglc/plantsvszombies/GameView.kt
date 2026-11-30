package com.anglc.plantsvszombies

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.concurrent.thread

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    private var renderThread: Thread? = null
    @Volatile private var running = false
    private var assetsReady = false
    private var loadError: String? = null
    private lateinit var assetStore: AssetStore
    private var control: GameControl? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pauseButton = android.graphics.RectF()
    private val muteButton = android.graphics.RectF()

    // letterbox scale from design resolution 800x600
    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        renderThread = thread(name = "PvZ-Render") {
            if (!assetsReady) {
                try {
                    assetStore = AssetStore(context.assets)
                    assetStore.loadAll()
                    control = GameControl(assetStore).also { it.start() }
                    assetsReady = true
                } catch (t: Throwable) {
                    loadError = t.message ?: t.toString()
                }
            }
            while (running) {
                val canvas = holder.lockCanvas() ?: continue
                try {
                    drawFrame(canvas)
                } finally {
                    holder.unlockCanvasAndPost(canvas)
                }
                SystemClock.sleep(16)
            }
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        val sx = width.toFloat() / C.SCREEN_WIDTH
        val sy = height.toFloat() / C.SCREEN_HEIGHT
        scale = minOf(sx, sy)
        offsetX = (width - C.SCREEN_WIDTH * scale) / 2f
        offsetY = (height - C.SCREEN_HEIGHT * scale) / 2f
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        renderThread?.join(1000)
        renderThread = null
    }

    private fun drawFrame(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        if (!assetsReady) {
            paint.color = Color.WHITE
            paint.textSize = 42f
            val msg = loadError?.let { "加载失败: $it" } ?: "正在加载资源…"
            canvas.drawText(msg, 80f, height / 2f, paint)
            return
        }
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)
        control?.update(canvas, SystemClock.uptimeMillis())
        canvas.restore()
        drawHudButtons(canvas)
    }

    private fun drawHudButtons(canvas: Canvas) {
        pauseButton.set(offsetX + 12f, offsetY + 12f, offsetX + 92f, offsetY + 52f)
        muteButton.set(offsetX + 100f, offsetY + 12f, offsetX + 180f, offsetY + 52f)
        paint.color = Color.argb(200, 30, 30, 30)
        canvas.drawRoundRect(pauseButton, 10f, 10f, paint)
        canvas.drawRoundRect(muteButton, 10f, 10f, paint)
        paint.color = Color.WHITE
        paint.textSize = 28f
        val paused = control?.paused == true
        canvas.drawText(if (paused) "▶" else "Ⅱ", pauseButton.left + 24f, pauseButton.bottom - 8f, paint)
        canvas.drawText(if (control?.musicMuted == true) "静音" else "♫", muteButton.left + 16f, muteButton.bottom - 8f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!assetsReady) return true
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            if (pauseButton.contains(event.x, event.y)) {
                control?.paused = control?.paused != true
                return true
            }
            if (muteButton.contains(event.x, event.y)) {
                toggleMute()
                return true
            }
        }
        if (control?.paused == true) return true
        val logicX = (event.x - offsetX) / scale
        val logicY = (event.y - offsetY) / scale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                control?.offerTouch(logicX, logicY, event.actionMasked == MotionEvent.ACTION_DOWN)
            }
            MotionEvent.ACTION_UP -> {
                control?.offerTouch(logicX, logicY, true)
            }
        }
        return true
    }

    fun toggleMute(): Boolean {
        val c = control ?: return false
        c.musicMuted = !c.musicMuted
        return c.musicMuted
    }
}
