package com.anglc.plantsvszombies

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

open class ZombieEntity(
    protected val assets: AssetStore,
    cx: Float,
    bottom: Float,
    val name: String,
    var health: Int,
    protected val headGroup: MutableList<GameEntity>?,
    var damage: Int = 1
) : GameEntity() {
    var state = C.WALK
    var losHead = false
    var helmet = false
    var isHypno = false
    var prey: GameEntity? = null
    var preyIsPlant = true
    protected var walkFrames = mutableListOf<Bitmap>()
    protected var attackFrames = mutableListOf<Bitmap>()
    protected var lostHeadWalk = mutableListOf<Bitmap>()
    protected var lostHeadAttack = mutableListOf<Bitmap>()
    protected var dieFrames = mutableListOf<Bitmap>()
    protected var boomDieFrames = mutableListOf<Bitmap>()
    protected var frames = mutableListOf<Bitmap>()
    protected var frameIndex = 0
    protected var walkTimer = 0L
    protected var animateTimer = 0L
    protected var attackTimer = 0L
    protected var animateInterval = 150L
    protected var iceSlowRatio = 1f
    protected var iceSlowTimer = 0L
    protected var hitTimer = 0L
    protected var freezeTimer = 0L
    protected var oldState = C.WALK
    var speed = 1
    protected var currentTime = 0L
    protected var freezeTrap: Bitmap? = null
    protected var imageXOffset = 0

    init {
        loadImages()
        frames = walkFrames
        image = frames.firstOrNull()
        setBottomCenter(cx, bottom)
    }

    protected open fun loadImages() {
        val base = when (name) {
            C.CONEHEAD_ZOMBIE -> "ConeheadZombie"
            C.BUCKETHEAD_ZOMBIE -> "BucketheadZombie"
            C.FLAG_ZOMBIE -> "FlagZombie"
            C.NEWSPAPER_ZOMBIE -> "NewspaperZombie"
            else -> "Zombie"
        }

        loadAnim(walkFrames, base)
        loadAnim(attackFrames, "${base}Attack")
        loadAnim(lostHeadWalk, if (base == "FlagZombie") "FlagZombieLostHead" else "ZombieLostHead")
        loadAnim(lostHeadAttack, if (base == "FlagZombie") "FlagZombieLostHeadAttack" else "ZombieLostHeadAttack")
        loadAnim(dieFrames, if (base == "NewspaperZombie") "NewspaperZombieDie" else "ZombieDie")
        loadAnim(boomDieFrames, C.BOOMDIE)

        if (walkFrames.isEmpty()) loadAnim(walkFrames, "Zombie")
        if (attackFrames.isEmpty()) attackFrames.addAll(walkFrames)
        if (lostHeadWalk.isEmpty()) lostHeadWalk.addAll(walkFrames)
        if (lostHeadAttack.isEmpty()) lostHeadAttack.addAll(attackFrames)
        if (dieFrames.isEmpty()) dieFrames.addAll(walkFrames)
    }

    protected fun loadAnim(out: MutableList<Bitmap>, animName: String) {
        val src = assets.frames(animName)
        out.clear()
        val ox = assets.zombieRect.optJSONObject(animName)?.optInt("x", 0) ?: 0
        for (frame in src) {
            val w = (frame.width - ox).coerceAtLeast(1)
            out.add(assets.crop(frame, ox, 0, w, frame.height, 1f, android.graphics.Color.BLACK))
        }
    }

    override fun update(currentTime: Long) {
        this.currentTime = currentTime
        handleState()
        updateIceSlow()
        animation()
    }

    protected fun handleState() {
        when (state) {
            C.WALK -> walking()
            C.ATTACK -> attacking()
            C.DIE -> dying()
            C.FREEZE -> freezing()
        }
    }

    protected open fun walking() {
        when {
            health <= 0 -> setDie()
            health <= C.LOSTHEAD_HEALTH && !losHead -> {
                changeFrames(lostHeadWalk)
                setLostHead()
            }
            health <= C.NORMAL_HEALTH && helmet -> {
                changeFrames(walkFrames)
                helmet = false
                if (name == C.NEWSPAPER_ZOMBIE) speed = 2
            }
        }
        if (currentTime - walkTimer > (C.ZOMBIE_WALK_INTERVAL * getTimeRatio()).toLong()) {
            walkTimer = currentTime
            x += if (isHypno) speed else -speed
        }
    }

    protected open fun attacking() {
        when {
            health <= 0 -> setDie()
            health <= C.LOSTHEAD_HEALTH && !losHead -> {
                changeFrames(lostHeadAttack)
                setLostHead()
            }
            health <= C.NORMAL_HEALTH && helmet -> {
                changeFrames(attackFrames)
                helmet = false
            }
        }
        if (currentTime - attackTimer > (C.ATTACK_INTERVAL * getTimeRatio()).toLong()) {
            val p = prey
            if (p != null) {
                when (p) {
                    is PlantEntity -> {
                        if (p is HypnoShroomPlant) p.setDamage(damage, this) else p.setDamage(damage)
                    }
                    is ZombieEntity -> p.setDamage(damage, false)
                }
            }
            attackTimer = currentTime
        }
        val p = prey
        if (p is PlantEntity && p.health <= 0) {
            prey = null
            setWalk()
        } else if (p is ZombieEntity && (p.dead || p.health <= 0)) {
            prey = null
            setWalk()
        }
    }

    protected fun dying() {}

    protected fun freezing() {
        if (health <= 0) setDie()
        else if (health <= C.LOSTHEAD_HEALTH && !losHead) {
            changeFrames(if (oldState == C.WALK) lostHeadWalk else lostHeadAttack)
            setLostHead()
        }
        if (currentTime - freezeTimer > C.FREEZE_TIME) setWalk()
    }

    fun setLostHead() {
        losHead = true
        headGroup?.add(ZombieHeadEntity(assets, centerX(), bottom()))
    }

    fun changeFrames(newFrames: List<Bitmap>) {
        frames.clear()
        frames.addAll(newFrames)
        frameIndex = 0
        val bottom = bottom()
        val cx = centerX()
        image = frames.firstOrNull()
        width = image?.width?.toFloat() ?: width
        height = image?.height?.toFloat() ?: height
        setBottomCenter(cx, bottom)
    }

    protected fun animation() {
        if (state == C.FREEZE) {
            alpha = 192
            return
        }
        if (frames.isEmpty()) return
        if (currentTime - animateTimer > (animateInterval * getTimeRatio()).toLong()) {
            frameIndex++
            if (frameIndex >= frames.size) {
                if (state == C.DIE) {
                    dead = true
                    return
                }
                frameIndex = 0
            }
            animateTimer = currentTime
        }
        image = frames.getOrNull(frameIndex)
        alpha = if (currentTime - hitTimer >= 200) 255 else 192
    }

    fun getTimeRatio() = iceSlowRatio

    fun updateIceSlow() {
        if (iceSlowRatio < 1f && currentTime - iceSlowTimer > C.ICE_SLOW_TIME) {
            iceSlowRatio = 1f
        }
    }

    fun setDamage(dmg: Int, ice: Boolean = false) {
        health -= dmg
        hitTimer = currentTime
        if (ice) {
            iceSlowRatio = 0.5f
            iceSlowTimer = currentTime
        }
    }

    fun setAttack(target: GameEntity, isPlant: Boolean = true) {
        state = C.ATTACK
        prey = target
        preyIsPlant = isPlant
        changeFrames(if (losHead) lostHeadAttack else attackFrames)
    }

    fun setWalk() {
        state = C.WALK
        changeFrames(if (losHead) lostHeadWalk else walkFrames)
    }

    fun setDie() {
        state = C.DIE
        changeFrames(dieFrames)
        frameIndex = 0
    }

    fun setBoomDie() {
        state = C.DIE
        changeFrames(if (boomDieFrames.isNotEmpty()) boomDieFrames else dieFrames)
        frameIndex = 0
    }

    fun setFreeze(trap: Bitmap?) {
        oldState = state
        state = C.FREEZE
        freezeTimer = currentTime
        freezeTrap = trap
    }

    fun setHypno() {
        isHypno = true
        setWalk()
    }

    fun drawFreezeTrap(canvas: Canvas) {
        val trap = freezeTrap ?: return
        if (state != C.FREEZE) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(trap, centerX() - trap.width / 2f, bottom() - trap.height / 2f, paint)
    }
}

class ZombieHeadEntity(assets: AssetStore, cx: Float, bottom: Float) : GameEntity() {
    private var frames = assets.frames(C.ZOMBIE_HEAD)
    private var frameIndex = 0
    private var timer = 0L
    private var start = 0L
    private var init = false

    init {
        image = frames.firstOrNull()
        setBottomCenter(cx, bottom)
    }

    override fun update(currentTime: Long) {
        if (!init) {
            start = currentTime
            init = true
        }
        if (currentTime - timer > 100 && frames.isNotEmpty()) {
            frameIndex++
            timer = currentTime
            if (frameIndex >= frames.size) {
                dead = true
                return
            }
            image = frames[frameIndex]
        }
        if (currentTime - start > 1000) dead = true
    }
}

class NormalZombie(assets: AssetStore, x: Float, y: Float, heads: MutableList<GameEntity>?) :
    ZombieEntity(assets, x, y, C.NORMAL_ZOMBIE, C.NORMAL_HEALTH, heads)

class FlagZombie(assets: AssetStore, x: Float, y: Float, heads: MutableList<GameEntity>?) :
    ZombieEntity(assets, x, y, C.FLAG_ZOMBIE, C.FLAG_HEALTH, heads)

class ConeHeadZombie(assets: AssetStore, x: Float, y: Float, heads: MutableList<GameEntity>?) :
    ZombieEntity(assets, x, y, C.CONEHEAD_ZOMBIE, C.CONEHEAD_HEALTH, heads) {
    init { helmet = true }
}

class BucketHeadZombie(assets: AssetStore, x: Float, y: Float, heads: MutableList<GameEntity>?) :
    ZombieEntity(assets, x, y, C.BUCKETHEAD_ZOMBIE, C.BUCKETHEAD_HEALTH, heads) {
    init { helmet = true }
}

class NewspaperZombie(assets: AssetStore, x: Float, y: Float, heads: MutableList<GameEntity>?) :
    ZombieEntity(assets, x, y, C.NEWSPAPER_ZOMBIE, C.NEWSPAPER_HEALTH, heads) {
    init { helmet = true }
}
