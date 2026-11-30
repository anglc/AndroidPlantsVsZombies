package com.anglc.plantsvszombies

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

data class TouchEvent(val x: Float, val y: Float, val down: Boolean)

abstract class GameState {
    var startTime = 0L
    var currentTime = 0L
    var done = false
    var next: String? = null
    var persist: MutableMap<String, Any> = mutableMapOf()
    var gameInfo: MutableMap<String, Any> = mutableMapOf()

    open fun startup(currentTime: Long, persist: MutableMap<String, Any>) {
        this.persist = persist
        this.gameInfo = persist
        this.currentTime = currentTime
        done = false
    }

    fun cleanup(): MutableMap<String, Any> {
        done = false
        return persist
    }

    abstract fun update(canvas: Canvas, currentTime: Long, touch: TouchEvent?)
}

class MainMenuState(private val assets: AssetStore) : GameState() {
    private var bg: Bitmap? = null
    private var optionFrames = listOf<Bitmap>()
    private var optionIndex = 0
    private var optionX = 435f
    private var optionY = 75f
    private var optionW = 0f
    private var optionH = 0f
    private var clicked = false
    private var optionTimer = 0L
    private var optionStart = 0L
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun startup(currentTime: Long, persist: MutableMap<String, Any>) {
        super.startup(currentTime, persist)
        next = C.LEVEL
        val menu = assets.first(C.MAIN_MENU_IMAGE)
        bg = if (menu != null && menu.width >= 880) {
            assets.crop(menu, 80, 0, 800, 600, 1f, null)
        } else menu
        val f0 = assets.first(C.OPTION_ADVENTURE + "_0")
        val f1 = assets.first(C.OPTION_ADVENTURE + "_1")
        optionFrames = listOfNotNull(f0, f1).map {
            Bitmap.createScaledBitmap(it, (it.width * 1.7f).toInt(), (it.height * 1.7f).toInt(), true)
        }
        if (optionFrames.isNotEmpty()) {
            optionW = optionFrames[0].width.toFloat()
            optionH = optionFrames[0].height.toFloat()
        } else {
            optionW = 280f
            optionH = 130f
        }
        clicked = false
    }

    override fun update(canvas: Canvas, currentTime: Long, touch: TouchEvent?) {
        this.currentTime = currentTime
        gameInfo[C.CURRENT_TIME] = currentTime
        if (!clicked && touch?.down == true) {
            if (touch.x in optionX..(optionX + optionW) && touch.y in optionY..(optionY + optionH)) {
                clicked = true
                optionTimer = currentTime
                optionStart = currentTime
            }
        } else if (clicked) {
            if (currentTime - optionTimer > 200 && optionFrames.size >= 2) {
                optionIndex = (optionIndex + 1) % 2
                optionTimer = currentTime
            }
            if (currentTime - optionStart > 800) done = true
        }

        if (bg != null) canvas.drawBitmap(bg!!, 0f, 0f, paint)
        else canvas.drawColor(Color.rgb(40, 80, 40))
        if (optionFrames.isNotEmpty()) {
            canvas.drawBitmap(optionFrames[optionIndex.coerceIn(0, optionFrames.lastIndex)], optionX, optionY, paint)
        } else {
            paint.color = Color.YELLOW
            paint.textSize = 36f
            canvas.drawText("开始冒险 (点这里)", optionX, optionY + 60f, paint)
        }
    }
}

class VictoryState(private val assets: AssetStore) : GameState() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var start = 0L

    override fun startup(currentTime: Long, persist: MutableMap<String, Any>) {
        super.startup(currentTime, persist)
        next = C.LEVEL
        start = currentTime
    }

    override fun update(canvas: Canvas, currentTime: Long, touch: TouchEvent?) {
        val img = assets.first(C.GAME_VICTORY_IMAGE)
        if (img != null) canvas.drawBitmap(img, 0f, 0f, paint)
        else {
            canvas.drawColor(Color.rgb(20, 100, 20))
            paint.color = Color.WHITE
            paint.textSize = 48f
            canvas.drawText("胜利！点击继续", 220f, 300f, paint)
        }
        if (touch?.down == true || currentTime - start > 2500) done = true
    }
}

class LoseState(private val assets: AssetStore) : GameState() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var start = 0L

    override fun startup(currentTime: Long, persist: MutableMap<String, Any>) {
        super.startup(currentTime, persist)
        next = C.MAIN_MENU
        // retry same level
        val num = (persist[C.LEVEL_NUM] as? Int) ?: 1
        persist[C.LEVEL_NUM] = num
        start = currentTime
    }

    override fun update(canvas: Canvas, currentTime: Long, touch: TouchEvent?) {
        val img = assets.first(C.GAME_LOOSE_IMAGE)
        if (img != null) canvas.drawBitmap(img, 0f, 0f, paint)
        else {
            canvas.drawColor(Color.rgb(80, 20, 20))
            paint.color = Color.WHITE
            paint.textSize = 48f
            canvas.drawText("失败…点击返回", 220f, 300f, paint)
        }
        if (touch?.down == true || currentTime - start > 2500) done = true
    }
}

class GameControl(private val assets: AssetStore) {
    private val gameInfo = mutableMapOf<String, Any>(
        C.CURRENT_TIME to 0L,
        C.LEVEL_NUM to C.START_LEVEL_NUM
    )
    private lateinit var states: Map<String, GameState>
    private lateinit var state: GameState
    private var stateName = C.MAIN_MENU
    private var pendingTouch: TouchEvent? = null
    var musicMuted = false
    var paused = false

    fun start() {
        states = mapOf(
            C.MAIN_MENU to MainMenuState(assets),
            C.GAME_VICTORY to VictoryState(assets),
            C.GAME_LOSE to LoseState(assets),
            C.LEVEL to LevelState(assets)
        )
        stateName = C.MAIN_MENU
        state = states.getValue(stateName)
        state.startup(0L, gameInfo)
    }

    fun offerTouch(x: Float, y: Float, down: Boolean) {
        pendingTouch = TouchEvent(x, y, down)
    }

    fun update(canvas: Canvas, currentTime: Long) {
        val touch = if (paused) null else pendingTouch
        pendingTouch = null
        if (!paused) {
            if (state.done) flipState(currentTime)
            state.update(canvas, currentTime, touch)
        } else {
            // Freeze logic time: redraw current state without consuming new touches.
            state.update(canvas, state.currentTime, null)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 0, 0, 0) }
            canvas.drawRect(0f, 0f, C.SCREEN_WIDTH.toFloat(), C.SCREEN_HEIGHT.toFloat(), paint)
            paint.color = Color.WHITE
            paint.textSize = 48f
            canvas.drawText("已暂停", 330f, 300f, paint)
        }
    }

    private fun flipState(currentTime: Long) {
        stateName = state.next ?: C.MAIN_MENU
        val persist = state.cleanup()
        state = states.getValue(stateName)
        state.startup(currentTime, persist)
    }
}
