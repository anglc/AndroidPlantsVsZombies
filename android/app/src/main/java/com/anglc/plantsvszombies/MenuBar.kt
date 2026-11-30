package com.anglc.plantsvszombies

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

val CARD_NAMES = listOf(
    C.CARD_SUNFLOWER, C.CARD_PEASHOOTER, C.CARD_SNOWPEASHOOTER, C.CARD_WALLNUT,
    C.CARD_CHERRYBOMB, C.CARD_THREEPEASHOOTER, C.CARD_REPEATERPEA, C.CARD_CHOMPER,
    C.CARD_PUFFSHROOM, C.CARD_POTATOMINE, C.CARD_SQUASH, C.CARD_SPIKEWEED,
    C.CARD_JALAPENO, C.CARD_SCAREDYSHROOM, C.CARD_SUNSHROOM, C.CARD_ICESHROOM,
    C.CARD_HYPNOSHROOM, C.CARD_WALLNUT, C.CARD_REDWALLNUT
)

val PLANT_NAMES = listOf(
    C.SUNFLOWER, C.PEASHOOTER, C.SNOWPEASHOOTER, C.WALLNUT,
    C.CHERRYBOMB, C.THREEPEASHOOTER, C.REPEATERPEA, C.CHOMPER,
    C.PUFFSHROOM, C.POTATOMINE, C.SQUASH, C.SPIKEWEED,
    C.JALAPENO, C.SCAREDYSHROOM, C.SUNSHROOM, C.ICESHROOM,
    C.HYPNOSHROOM, C.WALLNUTBOWLING, C.REDWALLNUTBOWLING
)

val PLANT_SUN = listOf(50, 100, 175, 50, 150, 325, 200, 150, 0, 25, 50, 100, 125, 25, 25, 75, 75, 0, 0)
val PLANT_FROZEN = listOf(
    7500L, 7500L, 7500L, 30000L, 50000L, 7500L, 7500L, 7500L, 7500L, 30000L,
    30000L, 7500L, 50000L, 7500L, 7500L, 50000L, 30000L, 0L, 0L
)

val ALL_CARD_LIST = (0..16).toList()
const val CARD_LIST_NUM = 8

fun getCardPool(names: List<String>): List<Int> {
    val pool = mutableListOf<Int>()
    for (tmp in names) {
        val idx = PLANT_NAMES.indexOf(tmp)
        if (idx >= 0) pool.add(idx)
    }
    return pool
}

class CardSlot(
    private val assets: AssetStore,
    var x: Float,
    var y: Float,
    val nameIndex: Int,
    scale: Float = 0.78f
) {
    val sunCost = PLANT_SUN[nameIndex]
    val frozenTime = PLANT_FROZEN[nameIndex]
    var frozenTimer = -frozenTime
    var selectable = true
    val plantName get() = PLANT_NAMES[nameIndex]
    val origImage: Bitmap
    var image: Bitmap
    val width: Float
    val height: Float

    init {
        val src = assets.first(CARD_NAMES[nameIndex]) ?: assets.frames(CARD_NAMES[nameIndex]).first()
        origImage = Bitmap.createScaledBitmap(
            src,
            (src.width * scale).toInt().coerceAtLeast(1),
            (src.height * scale).toInt().coerceAtLeast(1),
            true
        )
        image = origImage
        width = origImage.width.toFloat()
        height = origImage.height.toFloat()
    }

    fun right() = x + width
    fun bottom() = y + height

    fun contains(px: Float, py: Float) =
        px >= x && px <= right() && py >= y && py <= bottom()

    fun canClick(sunValue: Int, currentTime: Long) =
        sunCost <= sunValue && (currentTime - frozenTimer) > frozenTime

    fun setFrozenTime(currentTime: Long) {
        frozenTimer = currentTime
    }

    fun showImage(sunValue: Int, currentTime: Long): Bitmap {
        val time = currentTime - frozenTimer
        return when {
            time < frozenTime -> origImage // cooldown overlay drawn separately
            sunCost > sunValue -> origImage
            else -> origImage
        }
    }

    fun cooldownRatio(currentTime: Long): Float {
        val time = currentTime - frozenTimer
        return if (time < frozenTime) (frozenTime - time).toFloat() / frozenTime else 0f
    }

    fun needsDim(sunValue: Int, currentTime: Long): Boolean {
        val cooling = currentTime - frozenTimer < frozenTime
        return cooling || sunCost > sunValue || !selectable
    }
}

class PanelChooser(private val assets: AssetStore, cardIndices: List<Int>, var sunValue: Int) {
    private val bg = assets.first(C.PANEL_BACKGROUND)
    private val startBtn = assets.first(C.START_BUTTON)
    val cards = mutableListOf<CardSlot>()
    private val selected = mutableListOf<Int>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        var i = 0
        for (index in cardIndices) {
            val col = i % 8
            val row = i / 8
            val x = 22f + col * 53f
            val y = 87f + row * 74f
            cards.add(CardSlot(assets, x, y, index, 0.75f))
            i++
        }
    }

    fun checkCardClick(px: Float, py: Float) {
        for (card in cards) {
            if (!card.contains(px, py)) continue
            if (card.selectable && selected.size < CARD_LIST_NUM) {
                card.selectable = false
                selected.add(card.nameIndex)
            } else if (!card.selectable) {
                card.selectable = true
                selected.remove(card.nameIndex)
            }
            break
        }
    }

    fun checkStartButtonClick(px: Float, py: Float): Boolean {
        val btn = startBtn ?: return selected.size > 0 && px in 150f..350f && py in 520f..580f
        val bx = 155f
        val by = 547f
        return selected.size >= 1 &&
            px >= bx && px <= bx + btn.width && py >= by && py <= by + btn.height
    }

    fun getSelectedCards(): List<Int> =
        if (selected.isEmpty()) listOf(0, 1) else selected.toList()

    fun draw(canvas: Canvas) {
        bg?.let { canvas.drawBitmap(it, 0f, 0f, paint) }
        for (card in cards) {
            paint.alpha = if (card.selectable) 255 else 128
            canvas.drawBitmap(card.image, card.x, card.y, paint)
        }
        paint.alpha = 255
        startBtn?.let { canvas.drawBitmap(it, 155f, 547f, paint) }
        paint.color = Color.WHITE
        paint.textSize = 20f
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("已选 ${selected.size}/$CARD_LIST_NUM  阳光:$sunValue", 20f, 40f, paint)
    }
}

interface PlantBar {
    var sunValue: Int
    fun update(currentTime: Long)
    fun draw(canvas: Canvas)
    fun checkCardClick(px: Float, py: Float): Pair<String, CardSlot>?
    fun checkMenuBarClick(px: Float, py: Float): Boolean
    fun decreaseSunValue(v: Int)
    fun increaseSunValue(v: Int)
    fun setCardFrozenTime(plantName: String)
    fun deleteCard(card: CardSlot) {}
}

class MenuBarStatic(private val assets: AssetStore, cardIndices: List<Int>, sun: Int) : PlantBar {
    override var sunValue = sun
    private val bg = assets.first(C.MENUBAR_BACKGROUND)
    private val cards = mutableListOf<CardSlot>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(60, 60, 100)
        textSize = 18f
        typeface = Typeface.DEFAULT_BOLD
    }

    init {
        for ((i, index) in cardIndices.withIndex()) {
            val x = 80f + i * 53f
            cards.add(CardSlot(assets, x, 8f, index))
        }
    }

    override fun update(currentTime: Long) {}

    override fun draw(canvas: Canvas) {
        bg?.let { canvas.drawBitmap(it, 10f, 0f, paint) }
        for (card in cards) {
            paint.alpha = if (card.needsDim(sunValue, android.os.SystemClock.uptimeMillis())) 160 else 255
            canvas.drawBitmap(card.image, card.x, card.y, paint)
            val ratio = card.cooldownRatio(android.os.SystemClock.uptimeMillis())
            if (ratio > 0f) {
                paint.alpha = 120
                paint.color = Color.BLACK
                val h = card.height * ratio
                canvas.drawRect(card.x, card.y, card.right(), card.y + h, paint)
                paint.color = Color.WHITE
            }
        }
        paint.alpha = 255
        canvas.drawText("$sunValue", 28f, 72f, textPaint)
    }

    override fun checkCardClick(px: Float, py: Float): Pair<String, CardSlot>? {
        val now = android.os.SystemClock.uptimeMillis()
        for (card in cards) {
            if (card.contains(px, py) && card.canClick(sunValue, now)) {
                return card.plantName to card
            }
        }
        return null
    }

    override fun checkMenuBarClick(px: Float, py: Float) = py < 80f

    override fun decreaseSunValue(v: Int) {
        sunValue = (sunValue - v).coerceAtLeast(0)
    }

    override fun increaseSunValue(v: Int) {
        sunValue += v
    }

    override fun setCardFrozenTime(plantName: String) {
        val now = android.os.SystemClock.uptimeMillis()
        cards.filter { it.plantName == plantName }.forEach { it.setFrozenTime(now) }
    }
}

class MoveBar(private val assets: AssetStore, private val pool: List<Int>) : PlantBar {
    override var sunValue = 0
    private val bg = assets.first(C.MOVEBAR_BACKGROUND)
    private val cards = mutableListOf<CardSlot>()
    private var createTimer = -C.MOVEBAR_CARD_FRESH_TIME
    private var currentTime = 0L
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cardEndX = 680f

    override fun update(currentTime: Long) {
        this.currentTime = currentTime
        if (cards.isNotEmpty() && cards.last().right() > cardEndX) return
        if (currentTime - createTimer > C.MOVEBAR_CARD_FRESH_TIME) {
            createTimer = currentTime
            val idx = pool.random()
            cards.add(CardSlot(assets, 650f, 8f, idx))
        }
        for (card in cards) {
            if (card.x > 80f) card.x -= 1f
        }
    }

    override fun draw(canvas: Canvas) {
        bg?.let { canvas.drawBitmap(it, 10f, 0f, paint) }
        for (card in cards) {
            canvas.drawBitmap(card.image, card.x, card.y, paint)
        }
    }

    override fun checkCardClick(px: Float, py: Float): Pair<String, CardSlot>? {
        for (card in cards) {
            if (card.contains(px, py)) return card.plantName to card
        }
        return null
    }

    override fun checkMenuBarClick(px: Float, py: Float) = py < 80f
    override fun decreaseSunValue(v: Int) {}
    override fun increaseSunValue(v: Int) {}
    override fun setCardFrozenTime(plantName: String) {}
    override fun deleteCard(card: CardSlot) {
        cards.remove(card)
    }
}
