package com.anglc.plantsvszombies

import android.graphics.Bitmap

open class PlantEntity(
    protected val assets: AssetStore,
    cx: Float,
    bottom: Float,
    val name: String,
    var health: Int,
    protected var bulletGroup: MutableList<BulletEntity>?,
    scale: Float = 1f
) : GameEntity() {
    var state = C.IDLE
    var canSleep = false
    protected var frames: MutableList<Bitmap> = mutableListOf()
    protected var frameIndex = 0
    protected var animateTimer = 0L
    protected var animateInterval = 100L
    protected var hitTimer = 0L
    protected var currentTime = 0L
    protected var shootTimer = 0L

    init {
        loadImages(name, scale)
        image = frames.firstOrNull()
        setBottomCenter(cx, bottom)
    }

    protected open fun loadImages(n: String, scale: Float) {
        loadFrames(frames, n, scale)
    }

    protected fun loadFrames(
        out: MutableList<Bitmap>,
        n: String,
        scale: Float,
        colorKey: Int? = android.graphics.Color.BLACK
    ) {
        val src = assets.frames(n)
        val rect = assets.plantRect.frameRectOrNull(n)
        out.clear()
        for (frame in src) {
            out.add(
                if (rect != null) assets.crop(frame, rect.x, rect.y, rect.width, rect.height, scale, colorKey)
                else if (scale != 1f) {
                    val nw = (frame.width * scale).toInt().coerceAtLeast(1)
                    val nh = (frame.height * scale).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(frame, nw, nh, true)
                } else frame
            )
        }
    }

    fun changeFrames(newFrames: List<Bitmap>) {
        frames.clear()
        frames.addAll(newFrames)
        frameIndex = 0
        val bottom = bottom()
        val left = x
        image = frames.firstOrNull()
        width = image?.width?.toFloat() ?: width
        height = image?.height?.toFloat() ?: height
        x = left
        y = bottom - height
    }

    override fun update(currentTime: Long) {
        this.currentTime = currentTime
        handleState()
        animation()
    }

    protected open fun handleState() {
        when (state) {
            C.IDLE -> idling()
            C.ATTACK -> attacking()
            C.DIGEST -> digest()
            C.SLEEP -> {}
            C.CRY -> {}
            C.EXPLODE -> exploding()
        }
    }

    protected open fun idling() {}
    protected open fun attacking() {}
    protected open fun digest() {}
    protected open fun exploding() {}

    protected fun animation() {
        if (frames.isEmpty()) return
        if (currentTime - animateTimer > animateInterval) {
            frameIndex++
            if (frameIndex >= frames.size) frameIndex = 0
            animateTimer = currentTime
        }
        image = frames.getOrNull(frameIndex)
        alpha = if (currentTime - hitTimer >= 200) 255 else 192
    }

    open fun canAttack(zombie: ZombieEntity): Boolean =
        state != C.SLEEP && zombie.state != C.DIE && x <= zombie.right()

    fun setDamage(damage: Int) {
        health -= damage
        hitTimer = currentTime
    }

    open fun setAttack(zombie: ZombieEntity? = null, group: MutableList<ZombieEntity>? = null) {
        state = C.ATTACK
    }

    open fun setIdle() {
        state = C.IDLE
    }

    open fun setSleep() {
        state = C.SLEEP
    }

    fun getPosition(): Pair<Float, Float> = centerX() to bottom()
}

class SunFlowerPlant(
    assets: AssetStore,
    cx: Float,
    bottom: Float,
    private val sunGroup: MutableList<SunEntity>
) : PlantEntity(assets, cx, bottom, C.SUNFLOWER, C.PLANT_HEALTH, null) {
    private var sunTimer = 0L
    private var started = false

    override fun idling() {
        if (!started) {
            sunTimer = currentTime
            started = true
        }
        if (currentTime - sunTimer > C.FLOWER_SUN_INTERVAL) {
            sunTimer = currentTime
            sunGroup.add(SunEntity(assets, centerX(), y, centerX() - 30f, bottom() - 20f))
        }
    }
}

class SunShroomPlant(
    assets: AssetStore,
    cx: Float,
    bottom: Float,
    private val sunGroup: MutableList<SunEntity>
) : PlantEntity(assets, cx, bottom, C.SUNSHROOM, C.PLANT_HEALTH, null) {
    private var sunTimer = 0L
    private var started = false
    private var grown = false
    private var growTimer = 0L

    init {
        canSleep = true
        growTimer = 0L
    }

    override fun setSleep() {
        state = C.SLEEP
        val sleep = mutableListOf<Bitmap>()
        loadFrames(sleep, "SunShroomSleep", 1f, android.graphics.Color.WHITE)
        if (sleep.isNotEmpty()) changeFrames(sleep)
    }

    override fun idling() {
        if (!started) {
            sunTimer = currentTime
            growTimer = currentTime
            started = true
        }
        if (!grown && currentTime - growTimer > 20000) {
            grown = true
            val big = mutableListOf<Bitmap>()
            loadFrames(big, C.SUNSHROOM, 1f, android.graphics.Color.WHITE)
            if (big.isNotEmpty()) changeFrames(big)
        }
        val interval = if (grown) C.FLOWER_SUN_INTERVAL else C.FLOWER_SUN_INTERVAL / 2
        val value = if (grown) C.SUN_VALUE else 15
        if (currentTime - sunTimer > interval) {
            sunTimer = currentTime
            sunGroup.add(SunEntity(assets, centerX(), y, centerX() - 20f, bottom() - 20f, value))
        }
    }
}

open class ShooterPlant(
    assets: AssetStore,
    cx: Float,
    bottom: Float,
    name: String,
    bullets: MutableList<BulletEntity>,
    private val bulletName: String,
    private val ice: Boolean = false,
    private val doubleShot: Boolean = false
) : PlantEntity(assets, cx, bottom, name, C.PLANT_HEALTH, bullets) {
    private var secondShot = false
    private var secondTimer = 0L

    override fun attacking() {
        if (currentTime - shootTimer > 1400) {
            shootTimer = currentTime
            fire()
            if (doubleShot) {
                secondShot = true
                secondTimer = currentTime
            }
        }
        if (secondShot && currentTime - secondTimer > 200) {
            secondShot = false
            fire()
        }
    }

    private fun fire() {
        bulletGroup?.add(
            BulletEntity(assets, right() - 10f, y + 20f, y + 20f, bulletName, C.BULLET_DAMAGE_NORMAL, ice)
        )
    }
}

class PeaShooterPlant(assets: AssetStore, cx: Float, bottom: Float, bullets: MutableList<BulletEntity>) :
    ShooterPlant(assets, cx, bottom, C.PEASHOOTER, bullets, C.BULLET_PEA)

class SnowPeaPlant(assets: AssetStore, cx: Float, bottom: Float, bullets: MutableList<BulletEntity>) :
    ShooterPlant(assets, cx, bottom, C.SNOWPEASHOOTER, bullets, C.BULLET_PEA_ICE, ice = true)

class RepeaterPlant(assets: AssetStore, cx: Float, bottom: Float, bullets: MutableList<BulletEntity>) :
    ShooterPlant(assets, cx, bottom, C.REPEATERPEA, bullets, C.BULLET_PEA, doubleShot = true)

class ThreePeaPlant(
    assets: AssetStore,
    cx: Float,
    bottom: Float,
    private val allBullets: List<MutableList<BulletEntity>>,
    private val mapY: Int
) : PlantEntity(assets, cx, bottom, C.THREEPEASHOOTER, C.PLANT_HEALTH, allBullets.getOrNull(mapY)) {
    override fun attacking() {
        if (currentTime - shootTimer > 1400) {
            shootTimer = currentTime
            for (dy in -1..1) {
                val row = mapY + dy
                if (row !in allBullets.indices) continue
                val by = y + 20f + dy * C.GRID_Y_SIZE
                allBullets[row].add(
                    BulletEntity(assets, right() - 10f, y + 20f, by, C.BULLET_PEA, C.BULLET_DAMAGE_NORMAL, false)
                )
            }
        }
    }
}

class WallNutPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.WALLNUT, C.WALLNUT_HEALTH, null) {
    private var cracked = 0
    override fun idling() {
        when {
            health <= C.WALLNUT_CRACKED2_HEALTH && cracked < 2 -> {
                cracked = 2
                val f = mutableListOf<Bitmap>()
                loadFrames(f, "WallNut_cracked2", 1f)
                if (f.isNotEmpty()) changeFrames(f)
            }
            health <= C.WALLNUT_CRACKED1_HEALTH && cracked < 1 -> {
                cracked = 1
                val f = mutableListOf<Bitmap>()
                loadFrames(f, "WallNut_cracked1", 1f)
                if (f.isNotEmpty()) changeFrames(f)
            }
        }
    }
}

class CherryBombPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.CHERRYBOMB, C.PLANT_HEALTH, null) {
    var explodeXRange = 150
    var explodeYRange = 1
    private var boomTimer = 0L
    private var boomed = false

    override fun idling() {
        if (!boomed && frameIndex >= frames.size - 1 && frames.isNotEmpty()) {
            boomed = true
            boomTimer = currentTime
            state = C.EXPLODE
            val boom = mutableListOf<Bitmap>()
            loadFrames(boom, C.CHERRY_BOOM_IMAGE, 1f)
            if (boom.isNotEmpty()) changeFrames(boom)
            health = 0 // will be killed and trigger boom
        }
    }
}

class JalapenoPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.JALAPENO, C.PLANT_HEALTH, null) {
    var explodeXRange = 800
    var explodeYRange = 0
    private var boomed = false

    init {
        canSleep = false
    }

    override fun idling() {
        if (!boomed && frames.isNotEmpty() && frameIndex >= frames.size - 1) {
            boomed = true
            state = C.EXPLODE
            health = 0
        }
    }
}

class PotatoMinePlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.POTATOMINE, C.PLANT_HEALTH, null) {
    var isInit = true
    var explodeXRange = 60
    var explodeYRange = 0
    private var armTimer = 0L
    private var armed = false

    init {
        armTimer = 0L
    }

    override fun idling() {
        if (!armed) {
            if (armTimer == 0L) armTimer = currentTime
            if (currentTime - armTimer > 15000) {
                armed = true
                isInit = false
                val f = mutableListOf<Bitmap>()
                loadFrames(f, C.POTATOMINE, 1f, android.graphics.Color.WHITE)
                if (f.isNotEmpty()) changeFrames(f)
            }
        }
    }

    override fun setAttack(zombie: ZombieEntity?, group: MutableList<ZombieEntity>?) {
        if (!armed) return
        state = C.ATTACK
        health = 0
    }

    override fun canAttack(zombie: ZombieEntity): Boolean =
        armed && super.canAttack(zombie) && kotlin.math.abs(centerX() - zombie.centerX()) < 60
}

class ChomperPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.CHOMPER, C.PLANT_HEALTH, null) {
    private var prey: ZombieEntity? = null
    private var digestTimer = 0L

    override fun canAttack(zombie: ZombieEntity): Boolean =
        state == C.IDLE && zombie.state != C.DIE &&
            kotlin.math.abs(centerX() - zombie.centerX()) < 90 &&
            x <= zombie.right()

    override fun setAttack(zombie: ZombieEntity?, group: MutableList<ZombieEntity>?) {
        state = C.ATTACK
        prey = zombie
        zombie?.let {
            it.health = 0
            it.setDie()
        }
        digestTimer = currentTime
        state = C.DIGEST
        val f = mutableListOf<Bitmap>()
        loadFrames(f, "ChomperDigest", 1f)
        if (f.isNotEmpty()) changeFrames(f)
    }

    override fun digest() {
        if (currentTime - digestTimer > 25000) {
            state = C.IDLE
            val f = mutableListOf<Bitmap>()
            loadFrames(f, C.CHOMPER, 1f)
            if (f.isNotEmpty()) changeFrames(f)
        }
    }
}

class SquashPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.SQUASH, C.PLANT_HEALTH, null) {
    private var prey: ZombieEntity? = null
    private var attackTimer = 0L

    override fun canAttack(zombie: ZombieEntity): Boolean =
        state == C.IDLE && zombie.state != C.DIE &&
            kotlin.math.abs(centerX() - zombie.centerX()) < 100

    override fun setAttack(zombie: ZombieEntity?, group: MutableList<ZombieEntity>?) {
        state = C.ATTACK
        prey = zombie
        attackTimer = currentTime
        zombie?.let {
            x = it.centerX() - width / 2
        }
    }

    override fun attacking() {
        if (currentTime - attackTimer > 500) {
            prey?.let {
                it.health = 0
                it.setDie()
            }
            health = 0
        }
    }
}

class SpikeweedPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.SPIKEWEED, C.PLANT_HEALTH * 20, null) {
    private var targets: MutableList<ZombieEntity>? = null
    private var dmgTimer = 0L

    override fun setAttack(zombie: ZombieEntity?, group: MutableList<ZombieEntity>?) {
        state = C.ATTACK
        targets = group
    }

    override fun attacking() {
        if (currentTime - dmgTimer > 500) {
            dmgTimer = currentTime
            targets?.forEach {
                if (!it.dead && it.state != C.DIE && canAttack(it)) {
                    it.setDamage(1, false)
                }
            }
        }
    }

    override fun canAttack(zombie: ZombieEntity): Boolean =
        zombie.state != C.DIE && kotlin.math.abs(centerX() - zombie.centerX()) < 50
}

class PuffShroomPlant(assets: AssetStore, cx: Float, bottom: Float, bullets: MutableList<BulletEntity>) :
    PlantEntity(assets, cx, bottom, C.PUFFSHROOM, C.PLANT_HEALTH, bullets) {
    init { canSleep = true }

    override fun setSleep() {
        state = C.SLEEP
        val f = mutableListOf<Bitmap>()
        loadFrames(f, "PuffShroomSleep", 1f, android.graphics.Color.WHITE)
        if (f.isNotEmpty()) changeFrames(f)
    }

    override fun canAttack(zombie: ZombieEntity): Boolean =
        super.canAttack(zombie) && zombie.centerX() - centerX() < 250

    override fun attacking() {
        if (currentTime - shootTimer > 1400) {
            shootTimer = currentTime
            bulletGroup?.add(
                BulletEntity(assets, right(), y + 10f, y + 10f, C.BULLET_MUSHROOM, C.BULLET_DAMAGE_NORMAL, false)
            )
        }
    }
}

class ScaredyShroomPlant(assets: AssetStore, cx: Float, bottom: Float, bullets: MutableList<BulletEntity>) :
    PlantEntity(assets, cx, bottom, C.SCAREDYSHROOM, C.PLANT_HEALTH, bullets) {
    init { canSleep = true }

    override fun setSleep() {
        state = C.SLEEP
    }

    fun needCry(zombie: ZombieEntity): Boolean =
        zombie.state != C.DIE && kotlin.math.abs(centerX() - zombie.centerX()) < 80

    fun setCry() {
        state = C.CRY
    }

    override fun attacking() {
        if (currentTime - shootTimer > 1400) {
            shootTimer = currentTime
            bulletGroup?.add(
                BulletEntity(assets, right(), y + 10f, y + 10f, C.BULLET_MUSHROOM, C.BULLET_DAMAGE_NORMAL, false)
            )
        }
    }
}

class IceShroomPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.ICESHROOM, C.PLANT_HEALTH, null) {
    val trapFrames = mutableListOf<Bitmap>()
    private var boomed = false
    init {
        canSleep = true
        loadFrames(trapFrames, C.ICETRAP, 1f)
    }

    override fun setSleep() {
        state = C.SLEEP
        val f = mutableListOf<Bitmap>()
        loadFrames(f, "IceShroomSleep", 1f, android.graphics.Color.WHITE)
        if (f.isNotEmpty()) changeFrames(f)
    }

    override fun idling() {
        if (!boomed && frames.isNotEmpty() && frameIndex >= frames.size - 1) {
            boomed = true
            health = 0
        }
    }
}

class HypnoShroomPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.HYPNOSHROOM, C.PLANT_HEALTH, null) {
    var killZombie: ZombieEntity? = null
    init { canSleep = true }

    override fun setSleep() {
        state = C.SLEEP
        val f = mutableListOf<Bitmap>()
        loadFrames(f, "HypnoShroomSleep", 1f, android.graphics.Color.WHITE)
        if (f.isNotEmpty()) changeFrames(f)
    }

    fun setDamage(damage: Int, zombie: ZombieEntity) {
        health -= damage
        hitTimer = currentTime
        if (health <= 0) killZombie = zombie
    }
}

class WallNutBowlingPlant(
    assets: AssetStore,
    cx: Float,
    bottom: Float,
    private var mapY: Int,
    private val level: LevelState
) : PlantEntity(assets, cx, bottom, C.WALLNUTBOWLING, C.WALLNUT_HEALTH, null) {
    private val hitRows = mutableSetOf<Int>()
    private var dir = 0 // -1 up, 0 straight, 1 down

    override fun idling() {
        x += 4f
        if (dir != 0) {
            y += dir * 2f
            val (_, newY) = level.map.getMapIndex(centerX().toInt(), bottom().toInt())
            if (newY != mapY && newY in 0 until C.GRID_Y_LEN) {
                level.movePlantRow(this, mapY, newY)
                mapY = newY
            }
        }
        if (x > C.SCREEN_WIDTH) health = 0
    }

    fun canHit(row: Int) = row !in hitRows

    fun changeDirection(row: Int) {
        hitRows.add(row)
        dir = when {
            row <= 0 -> 1
            row >= C.GRID_Y_LEN - 1 -> -1
            else -> if (kotlin.random.Random.nextBoolean()) 1 else -1
        }
    }
}

class RedWallNutBowlingPlant(assets: AssetStore, cx: Float, bottom: Float) :
    PlantEntity(assets, cx, bottom, C.REDWALLNUTBOWLING, C.WALLNUT_HEALTH, null) {
    var explodeXRange = 90
    var explodeYRange = 1

    override fun idling() {
        x += 4f
        if (x > C.SCREEN_WIDTH) health = 0
    }

    override fun setAttack(zombie: ZombieEntity?, group: MutableList<ZombieEntity>?) {
        state = C.ATTACK
        health = 0
    }
}
