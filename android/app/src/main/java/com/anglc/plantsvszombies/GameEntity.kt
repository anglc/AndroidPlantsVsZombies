package com.anglc.plantsvszombies

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

open class GameEntity {
    var x = 0f
    var y = 0f
    var width = 0f
    var height = 0f
    var dead = false
    var image: Bitmap? = null
    var alpha = 255
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    open fun update(currentTime: Long) {}

    open fun draw(canvas: Canvas) {
        val bmp = image ?: return
        paint.alpha = alpha
        canvas.drawBitmap(bmp, x, y, paint)
    }

    fun setBottomCenter(cx: Float, bottom: Float) {
        val bmp = image
        width = bmp?.width?.toFloat() ?: width
        height = bmp?.height?.toFloat() ?: height
        x = cx - width / 2f
        y = bottom - height
    }

    fun centerX() = x + width / 2f
    fun centerY() = y + height / 2f
    fun right() = x + width
    fun bottom() = y + height
    fun left() = x
    fun top() = y

    fun contains(px: Float, py: Float) =
        px >= x && px <= right() && py >= y && py <= bottom()

    fun collides(other: GameEntity, ratio: Float = 0.7f): Boolean {
        val r1 = minOf(width, height) * 0.5f * ratio
        val r2 = minOf(other.width, other.height) * 0.5f * ratio
        val dx = centerX() - other.centerX()
        val dy = centerY() - other.centerY()
        return dx * dx + dy * dy <= (r1 + r2) * (r1 + r2)
    }

    fun bounds() = RectF(x, y, right(), bottom())
}

class SunEntity(
    private val assets: AssetStore,
    startX: Float,
    startY: Float,
    private val destX: Float,
    private val destY: Float,
    val sunValue: Int = C.SUN_VALUE
) : GameEntity() {
    private var frames: List<Bitmap> = assets.frames(C.SUN)
    private var frameIndex = 0
    private var animateTimer = 0L
    private var createTime = 0L
    private var initialized = false

    init {
        image = frames.firstOrNull()
        width = image?.width?.toFloat() ?: 40f
        height = image?.height?.toFloat() ?: 40f
        x = startX - width / 2f
        y = startY
    }

    override fun update(currentTime: Long) {
        if (!initialized) {
            createTime = currentTime
            initialized = true
        }
        if (y < destY) {
            y = (y + 2f).coerceAtMost(destY)
            x += ((destX - (x + width / 2f)) * 0.02f)
        }
        if (currentTime - animateTimer > 100 && frames.isNotEmpty()) {
            frameIndex = (frameIndex + 1) % frames.size
            image = frames[frameIndex]
            animateTimer = currentTime
        }
        if (currentTime - createTime > C.SUN_LIVE_TIME) dead = true
    }
}

class BulletEntity(
    private val assets: AssetStore,
    startX: Float,
    startY: Float,
    private val destY: Float,
    private val name: String,
    val damage: Int,
    val ice: Boolean
) : GameEntity() {
    var state = C.FLY
    private var explodeTimer = 0L
    private var currentTime = 0L
    private val yVel = if (destY > startY) 4f else -4f
    private val flyFrames: List<Bitmap>
    private val explodeFrames: List<Bitmap>

    init {
        val rect = assets.plantRect.frameRectOrNull(name)
        flyFrames = loadCropped(name, rect)
        val explodeName = if (name == C.BULLET_MUSHROOM) "BulletMushRoomExplode" else "PeaNormalExplode"
        explodeFrames = loadCropped(explodeName, assets.plantRect.frameRectOrNull(explodeName))
        image = flyFrames.firstOrNull()
        width = image?.width?.toFloat() ?: 20f
        height = image?.height?.toFloat() ?: 20f
        x = startX
        y = startY
    }

    private fun loadCropped(n: String, rect: FrameRect?): List<Bitmap> {
        val src = assets.frames(n)
        if (src.isEmpty()) return emptyList()
        return if (rect != null) {
            src.map { assets.crop(it, rect.x, rect.y, rect.width, rect.height) }
        } else src
    }

    override fun update(currentTime: Long) {
        this.currentTime = currentTime
        when (state) {
            C.FLY -> {
                if (y != destY) {
                    y += yVel
                    if (yVel * (destY - y) < 0) y = destY
                }
                x += 4f
                if (x > C.SCREEN_WIDTH) dead = true
            }
            C.EXPLODE -> if (currentTime - explodeTimer > 500) dead = true
        }
    }

    fun setExplode() {
        state = C.EXPLODE
        explodeTimer = currentTime
        image = explodeFrames.firstOrNull() ?: image
    }
}

class CarEntity(
    assets: AssetStore,
    xPos: Float,
    bottom: Float,
    val mapY: Int
) : GameEntity() {
    var state = C.IDLE

    init {
        image = assets.first(C.CAR) ?: assets.frames(C.CAR).firstOrNull()
        // car may be single image stored as list
        if (image == null) {
            val frames = assets.frames(C.CAR)
            image = frames.firstOrNull()
        }
        // Also try lowercase path name used in resources
        if (image == null) image = assets.first("Car")
        width = image?.width?.toFloat() ?: 60f
        height = image?.height?.toFloat() ?: 50f
        x = xPos
        y = bottom - height
    }

    override fun update(currentTime: Long) {
        if (state == C.WALK) {
            x += 4f
            if (x > C.SCREEN_WIDTH) dead = true
        }
    }

    fun setWalk() {
        if (state == C.IDLE) state = C.WALK
    }
}
