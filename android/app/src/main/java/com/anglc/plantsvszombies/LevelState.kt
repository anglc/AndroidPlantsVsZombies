package com.anglc.plantsvszombies

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import org.json.JSONObject

class LevelState(private val assets: AssetStore) : GameState() {
    lateinit var map: MapGrid
    private lateinit var mapData: JSONObject
    private var background: Bitmap? = null
    private var bgIndex = 0
    private var viewportX = C.BACKGROUND_OFFSET_X
    private var barType = C.CHOOSEBAR_STATIC
    private var phase = C.CHOOSE
    private var panel: PanelChooser? = null
    private var menubar: PlantBar? = null
    private val sunGroup = mutableListOf<SunEntity>()
    private val headGroup = mutableListOf<GameEntity>()
    private val plantGroups = List(C.GRID_Y_LEN) { mutableListOf<PlantEntity>() }
    private val zombieGroups = List(C.GRID_Y_LEN) { mutableListOf<ZombieEntity>() }
    private val hypnoGroups = List(C.GRID_Y_LEN) { mutableListOf<ZombieEntity>() }
    private val bulletGroups = List(C.GRID_Y_LEN) { mutableListOf<BulletEntity>() }
    private val cars = mutableListOf<CarEntity>()
    private val zombieList = mutableListOf<Triple<Long, String, Int>>()
    private var zombieStartTime = 0L
    private var produceSun = false
    private var sunTimer = 0L
    private var dragPlant = false
    private var plantName: String? = null
    private var selectPlant: CardSlot? = null
    private var mouseImage: Bitmap? = null
    private var hintImage: Bitmap? = null
    private var hintX = 0f
    private var hintY = 0f
    private var hintPlant = false
    private var fingerX = 0f
    private var fingerY = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val srcRect = Rect()
    private val dstRect = Rect()

    override fun startup(currentTime: Long, persist: MutableMap<String, Any>) {
        gameInfo = persist
        this.persist = persist
        map = MapGrid(C.GRID_X_LEN, C.GRID_Y_LEN)
        val levelNum = (persist[C.LEVEL_NUM] as? Int) ?: C.START_LEVEL_NUM
        // wrap levels 1..5 (0 may exist)
        val safeLevel = when {
            levelNum < 0 -> 1
            levelNum > 5 -> ((levelNum - 1) % 5) + 1
            else -> levelNum
        }
        persist[C.LEVEL_NUM] = safeLevel
        mapData = try {
            assets.levelJson(safeLevel)
        } catch (_: Exception) {
            assets.levelJson(1)
        }
        setupBackground()
        initState()
    }

    private fun setupBackground() {
        bgIndex = mapData.optInt(C.BACKGROUND_TYPE, 0)
        val frames = assets.frames(C.BACKGROUND_NAME)
        background = frames.getOrNull(bgIndex) ?: frames.firstOrNull()
        viewportX = C.BACKGROUND_OFFSET_X
    }

    private fun initState() {
        barType = mapData.optInt(C.CHOOSEBAR_TYPE, C.CHOOSEBAR_STATIC)
        if (barType == C.CHOOSEBAR_STATIC) {
            initChoose()
        } else {
            val poolNames = mutableListOf<String>()
            val arr = mapData.optJSONArray(C.CARD_POOL)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    poolNames.add(arr.getJSONObject(i).getString("name"))
                }
            }
            initPlay(getCardPool(poolNames))
            if (barType == C.CHOOSEBAR_BOWLING) initBowlingMap()
        }
    }

    private fun initBowlingMap() {
        for (x in 3 until map.width) {
            for (y in 0 until map.height) {
                map.setMapGridType(x, y, C.MAP_EXIST)
            }
        }
    }

    private fun initChoose() {
        phase = C.CHOOSE
        panel = PanelChooser(assets, ALL_CARD_LIST, mapData.optInt(C.INIT_SUN_NAME, 50))
    }

    private fun initPlay(cardList: List<Int>) {
        phase = C.PLAY
        menubar = if (barType == C.CHOOSEBAR_STATIC) {
            MenuBarStatic(assets, cardList, mapData.optInt(C.INIT_SUN_NAME, 50))
        } else {
            MoveBar(assets, cardList.ifEmpty { listOf(0, 1) })
        }
        dragPlant = false
        produceSun = bgIndex == C.BACKGROUND_DAY && barType == C.CHOOSEBAR_STATIC
        sunTimer = 0L
        removeMouseImage()
        setupGroups()
        setupZombies()
        setupCars()
        zombieStartTime = 0L
    }

    private fun setupGroups() {
        sunGroup.clear()
        headGroup.clear()
        plantGroups.forEach { it.clear() }
        zombieGroups.forEach { it.clear() }
        hypnoGroups.forEach { it.clear() }
        bulletGroups.forEach { it.clear() }
    }

    private fun setupZombies() {
        zombieList.clear()
        val arr = mapData.getJSONArray(C.ZOMBIE_LIST)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            zombieList.add(Triple(o.getLong("time"), o.getString("name"), o.getInt("map_y")))
        }
        zombieList.sortBy { it.first }
    }

    private fun setupCars() {
        cars.clear()
        for (i in 0 until C.GRID_Y_LEN) {
            val (_, y) = map.getMapGridPos(0, i)
            cars.add(CarEntity(assets, -25f, y + 20f, i))
        }
    }

    override fun update(canvas: Canvas, currentTime: Long, touch: TouchEvent?) {
        gameInfo[C.CURRENT_TIME] = currentTime
        this.currentTime = currentTime
        if (touch != null) {
            fingerX = touch.x
            fingerY = touch.y
        }
        when (phase) {
            C.CHOOSE -> choose(touch)
            C.PLAY -> play(touch)
        }
        draw(canvas)
    }

    private fun choose(touch: TouchEvent?) {
        if (touch?.down == true) {
            panel?.checkCardClick(touch.x, touch.y)
            if (panel?.checkStartButtonClick(touch.x, touch.y) == true) {
                initPlay(panel!!.getSelectedCards())
            }
        }
    }

    private fun play(touch: TouchEvent?) {
        if (zombieStartTime == 0L) zombieStartTime = currentTime
        else if (zombieList.isNotEmpty()) {
            val data = zombieList.first()
            if (data.first <= currentTime - zombieStartTime) {
                createZombie(data.second, data.third)
                zombieList.removeAt(0)
            }
        }

        for (i in 0 until C.GRID_Y_LEN) {
            bulletGroups[i].forEach { it.update(currentTime) }
            plantGroups[i].forEach { it.update(currentTime) }
            zombieGroups[i].forEach { it.update(currentTime) }
            hypnoGroups[i].forEach { it.update(currentTime) }
            hypnoGroups[i].removeAll { it.dead || it.x > C.SCREEN_WIDTH }
            bulletGroups[i].removeAll { it.dead }
            plantGroups[i].removeAll { it.dead }
            zombieGroups[i].removeAll { it.dead }
        }
        headGroup.forEach { it.update(currentTime) }
        sunGroup.forEach { it.update(currentTime) }
        headGroup.removeAll { it.dead }
        sunGroup.removeAll { it.dead }

        val mb = menubar ?: return
        if (!dragPlant && touch?.down == true) {
            val result = mb.checkCardClick(touch.x, touch.y)
            if (result != null) setupMouseImage(result.first, result.second)
            else {
                for (sun in sunGroup.toList()) {
                    if (sun.contains(touch.x, touch.y)) {
                        mb.increaseSunValue(sun.sunValue)
                        sun.dead = true
                    }
                }
            }
        } else if (dragPlant) {
            when {
                touch?.down == true && mb.checkMenuBarClick(touch.x, touch.y) -> removeMouseImage()
                touch?.down == true -> addPlant()
                touch != null -> setupHintImage(touch.x, touch.y)
            }
        }

        if (produceSun) {
            if (sunTimer == 0L) sunTimer = currentTime
            if (currentTime - sunTimer > C.PRODUCE_SUN_INTERVAL) {
                sunTimer = currentTime
                val (mx, my) = map.getRandomMapIndex()
                val (x, y) = map.getMapGridPos(mx, my)
                sunGroup.add(SunEntity(assets, x.toFloat(), 0f, x.toFloat(), y.toFloat()))
            }
        }

        cars.forEach { it.update(currentTime) }
        cars.removeAll { it.dead }
        mb.update(currentTime)

        checkBulletCollisions()
        checkZombieCollisions()
        checkPlants()
        checkCarCollisions()
        checkGameState()
    }

    private fun createZombie(name: String, mapY: Int) {
        val (_, y) = map.getMapGridPos(0, mapY)
        val z: ZombieEntity = when (name) {
            C.CONEHEAD_ZOMBIE -> ConeHeadZombie(assets, C.ZOMBIE_START_X.toFloat(), y.toFloat(), headGroup)
            C.BUCKETHEAD_ZOMBIE -> BucketHeadZombie(assets, C.ZOMBIE_START_X.toFloat(), y.toFloat(), headGroup)
            C.FLAG_ZOMBIE -> FlagZombie(assets, C.ZOMBIE_START_X.toFloat(), y.toFloat(), headGroup)
            C.NEWSPAPER_ZOMBIE -> NewspaperZombie(assets, C.ZOMBIE_START_X.toFloat(), y.toFloat(), headGroup)
            else -> NormalZombie(assets, C.ZOMBIE_START_X.toFloat(), y.toFloat(), headGroup)
        }
        zombieGroups[mapY.coerceIn(0, C.GRID_Y_LEN - 1)].add(z)
    }

    private fun addPlant() {
        val pos = map.showPlant(fingerX.toInt(), fingerY.toInt()) ?: return
        val (x, y) = pos
        val (mapX, mapY) = map.getMapIndex(x, y)
        val pname = plantName ?: return
        val newPlant: PlantEntity = when (pname) {
            C.SUNFLOWER -> SunFlowerPlant(assets, x.toFloat(), y.toFloat(), sunGroup)
            C.PEASHOOTER -> PeaShooterPlant(assets, x.toFloat(), y.toFloat(), bulletGroups[mapY])
            C.SNOWPEASHOOTER -> SnowPeaPlant(assets, x.toFloat(), y.toFloat(), bulletGroups[mapY])
            C.WALLNUT -> WallNutPlant(assets, x.toFloat(), y.toFloat())
            C.CHERRYBOMB -> CherryBombPlant(assets, x.toFloat(), y.toFloat())
            C.THREEPEASHOOTER -> ThreePeaPlant(assets, x.toFloat(), y.toFloat(), bulletGroups, mapY)
            C.REPEATERPEA -> RepeaterPlant(assets, x.toFloat(), y.toFloat(), bulletGroups[mapY])
            C.CHOMPER -> ChomperPlant(assets, x.toFloat(), y.toFloat())
            C.PUFFSHROOM -> PuffShroomPlant(assets, x.toFloat(), y.toFloat(), bulletGroups[mapY])
            C.POTATOMINE -> PotatoMinePlant(assets, x.toFloat(), y.toFloat())
            C.SQUASH -> SquashPlant(assets, x.toFloat(), y.toFloat())
            C.SPIKEWEED -> SpikeweedPlant(assets, x.toFloat(), y.toFloat())
            C.JALAPENO -> JalapenoPlant(assets, x.toFloat(), y.toFloat())
            C.SCAREDYSHROOM -> ScaredyShroomPlant(assets, x.toFloat(), y.toFloat(), bulletGroups[mapY])
            C.SUNSHROOM -> SunShroomPlant(assets, x.toFloat(), y.toFloat(), sunGroup)
            C.ICESHROOM -> IceShroomPlant(assets, x.toFloat(), y.toFloat())
            C.HYPNOSHROOM -> HypnoShroomPlant(assets, x.toFloat(), y.toFloat())
            C.WALLNUTBOWLING -> WallNutBowlingPlant(assets, x.toFloat(), y.toFloat(), mapY, this)
            C.REDWALLNUTBOWLING -> RedWallNutBowlingPlant(assets, x.toFloat(), y.toFloat())
            else -> return
        }
        if (newPlant.canSleep && bgIndex == C.BACKGROUND_DAY) newPlant.setSleep()
        plantGroups[mapY].add(newPlant)
        val mb = menubar!!
        if (barType == C.CHOOSEBAR_STATIC) {
            mb.decreaseSunValue(selectPlant?.sunCost ?: 0)
            mb.setCardFrozenTime(pname)
        } else {
            selectPlant?.let { mb.deleteCard(it) }
        }
        if (barType != C.CHOOSEBAR_BOWLING) map.setMapGridType(mapX, mapY, C.MAP_EXIST)
        removeMouseImage()
    }

    fun movePlantRow(plant: PlantEntity, from: Int, to: Int) {
        plantGroups[from].remove(plant)
        plantGroups[to].add(plant)
    }

    private fun setupHintImage(px: Float, py: Float) {
        val pos = map.showPlant(px.toInt(), py.toInt())
        if (pos != null && mouseImage != null) {
            hintPlant = true
            hintX = pos.first.toFloat()
            hintY = pos.second.toFloat()
            hintImage = mouseImage
        } else hintPlant = false
    }

    private fun setupMouseImage(name: String, card: CardSlot) {
        val frames = assets.frames(name)
        val rect = assets.plantRect.frameRectOrNull(name)
        val src = frames.firstOrNull() ?: return
        mouseImage = if (rect != null) {
            assets.crop(src, rect.x, rect.y, rect.width, rect.height)
        } else src
        dragPlant = true
        plantName = name
        selectPlant = card
    }

    private fun removeMouseImage() {
        dragPlant = false
        mouseImage = null
        hintImage = null
        hintPlant = false
        plantName = null
        selectPlant = null
    }

    private fun checkBulletCollisions() {
        for (i in 0 until C.GRID_Y_LEN) {
            for (bullet in bulletGroups[i]) {
                if (bullet.state != C.FLY) continue
                val zombie = zombieGroups[i].firstOrNull { !it.dead && it.state != C.DIE && bullet.collides(it) }
                if (zombie != null) {
                    zombie.setDamage(bullet.damage, bullet.ice)
                    bullet.setExplode()
                }
            }
        }
    }

    private fun checkZombieCollisions() {
        val ratio = if (barType == C.CHOOSEBAR_BOWLING) 0.6f else 0.7f
        for (i in 0 until C.GRID_Y_LEN) {
            for (zombie in zombieGroups[i]) {
                if (zombie.state != C.WALK) continue
                val plant = plantGroups[i].firstOrNull { zombie.collides(it, ratio) } ?: continue
                when (plant.name) {
                    C.WALLNUTBOWLING -> {
                        val bowl = plant as WallNutBowlingPlant
                        if (bowl.canHit(i)) {
                            zombie.setDamage(C.WALLNUT_BOWLING_DAMAGE)
                            bowl.changeDirection(i)
                        }
                    }
                    C.REDWALLNUTBOWLING -> if (plant.state == C.IDLE) plant.setAttack()
                    C.SPIKEWEED -> {}
                    else -> zombie.setAttack(plant)
                }
            }
            for (hypno in hypnoGroups[i]) {
                if (hypno.health <= 0) continue
                for (zombie in zombieGroups[i]) {
                    if (zombie.state == C.DIE || !hypno.collides(zombie, ratio)) continue
                    if (zombie.state == C.WALK) zombie.setAttack(hypno, false)
                    if (hypno.state == C.WALK) hypno.setAttack(zombie, false)
                }
            }
        }
    }

    private fun checkCarCollisions() {
        for (car in cars.toList()) {
            for (zombie in zombieGroups[car.mapY].toList()) {
                if (zombie.state != C.DIE && car.collides(zombie, 0.8f)) {
                    car.setWalk()
                    zombie.setDie()
                }
            }
        }
    }

    private fun boomZombies(x: Float, mapY: Int, yRange: Int, xRange: Int) {
        for (i in 0 until C.GRID_Y_LEN) {
            if (kotlin.math.abs(i - mapY) > yRange) continue
            for (zombie in zombieGroups[i]) {
                if (kotlin.math.abs(zombie.centerX() - x) <= xRange) zombie.setBoomDie()
            }
        }
    }

    private fun freezeZombies(plant: IceShroomPlant) {
        for (i in 0 until C.GRID_Y_LEN) {
            for (zombie in zombieGroups[i]) {
                if (zombie.centerX() < C.SCREEN_WIDTH) {
                    zombie.setFreeze(plant.trapFrames.firstOrNull())
                }
            }
        }
    }

    private fun killPlant(plant: PlantEntity, row: Int) {
        val (x, y) = plant.getPosition()
        val (mapX, mapY) = map.getMapIndex(x.toInt(), y.toInt())
        if (barType != C.CHOOSEBAR_BOWLING) map.setMapGridType(mapX, mapY, C.MAP_EMPTY)
        when {
            plant is CherryBombPlant || plant is JalapenoPlant ||
                (plant is PotatoMinePlant && !plant.isInit) ||
                plant is RedWallNutBowlingPlant -> {
                val yRange = when (plant) {
                    is CherryBombPlant -> plant.explodeYRange
                    is JalapenoPlant -> plant.explodeYRange
                    is PotatoMinePlant -> plant.explodeYRange
                    is RedWallNutBowlingPlant -> plant.explodeYRange
                    else -> 0
                }
                val xRange = when (plant) {
                    is CherryBombPlant -> plant.explodeXRange
                    is JalapenoPlant -> plant.explodeXRange
                    is PotatoMinePlant -> plant.explodeXRange
                    is RedWallNutBowlingPlant -> plant.explodeXRange
                    else -> 0
                }
                boomZombies(plant.centerX(), mapY, yRange, xRange)
            }
            plant is IceShroomPlant && plant.state != C.SLEEP -> freezeZombies(plant)
            plant is HypnoShroomPlant && plant.state != C.SLEEP -> {
                val zombie = plant.killZombie
                if (zombie != null) {
                    zombie.setHypno()
                    val (_, zy) = map.getMapIndex(zombie.centerX().toInt(), zombie.bottom().toInt())
                    val rowZ = zy.coerceIn(0, C.GRID_Y_LEN - 1)
                    zombieGroups[rowZ].remove(zombie)
                    hypnoGroups[rowZ].add(zombie)
                }
            }
        }
        plant.dead = true
        plantGroups[row].remove(plant)
    }

    private fun checkPlant(plant: PlantEntity, i: Int) {
        val zombieLen = zombieGroups[i].size
        when (plant.name) {
            C.THREEPEASHOOTER -> {
                val nearby = zombieLen > 0 ||
                    (i - 1 >= 0 && zombieGroups[i - 1].isNotEmpty()) ||
                    (i + 1 < C.GRID_Y_LEN && zombieGroups[i + 1].isNotEmpty())
                if (plant.state == C.IDLE && nearby) plant.setAttack()
                else if (plant.state == C.ATTACK && !nearby) plant.setIdle()
            }
            C.CHOMPER -> {
                for (z in zombieGroups[i]) if (plant.canAttack(z)) {
                    plant.setAttack(z, zombieGroups[i]); break
                }
            }
            C.POTATOMINE, C.SQUASH -> {
                for (z in zombieGroups[i]) if (plant.canAttack(z)) {
                    plant.setAttack(z, zombieGroups[i]); break
                }
            }
            C.SPIKEWEED -> {
                val can = zombieGroups[i].any { plant.canAttack(it) }
                if (plant.state == C.IDLE && can) plant.setAttack(null, zombieGroups[i])
                else if (plant.state == C.ATTACK && !can) plant.setIdle()
            }
            C.SCAREDYSHROOM -> {
                val p = plant as ScaredyShroomPlant
                val needCry = zombieGroups[i].any { p.needCry(it) }
                val can = zombieGroups[i].any { p.canAttack(it) }
                when {
                    needCry && p.state != C.CRY -> p.setCry()
                    !needCry && can && p.state != C.ATTACK -> p.setAttack()
                    !needCry && !can && p.state != C.IDLE -> p.setIdle()
                }
            }
            C.WALLNUTBOWLING, C.REDWALLNUTBOWLING -> {}
            else -> {
                val can = zombieGroups[i].any { plant.canAttack(it) }
                if (plant.state == C.IDLE && can) plant.setAttack()
                else if (plant.state == C.ATTACK && !can) plant.setIdle()
            }
        }
    }

    private fun checkPlants() {
        for (i in 0 until C.GRID_Y_LEN) {
            for (plant in plantGroups[i].toList()) {
                if (plant.state != C.SLEEP) checkPlant(plant, i)
                if (plant.health <= 0 && plant.state != C.DIGEST) killPlant(plant, i)
            }
        }
    }

    private fun checkVictory(): Boolean {
        if (zombieList.isNotEmpty()) return false
        return zombieGroups.all { it.isEmpty() }
    }

    private fun checkLose(): Boolean =
        zombieGroups.any { row -> row.any { it.right() < 0 } }

    private fun checkGameState() {
        if (checkVictory()) {
            val num = (gameInfo[C.LEVEL_NUM] as Int) + 1
            gameInfo[C.LEVEL_NUM] = num
            next = C.GAME_VICTORY
            done = true
        } else if (checkLose()) {
            next = C.GAME_LOSE
            done = true
        }
    }

    private fun draw(canvas: Canvas) {
        val bg = background
        if (bg != null) {
            srcRect.set(viewportX, 0, viewportX + C.SCREEN_WIDTH, C.SCREEN_HEIGHT.coerceAtMost(bg.height))
            if (srcRect.right > bg.width) srcRect.right = bg.width
            dstRect.set(0, 0, C.SCREEN_WIDTH, C.SCREEN_HEIGHT)
            canvas.drawBitmap(bg, srcRect, dstRect, paint)
        } else {
            canvas.drawColor(Color.rgb(100, 160, 60))
        }

        if (phase == C.CHOOSE) {
            panel?.draw(canvas)
        } else {
            menubar?.draw(canvas)
            for (i in 0 until C.GRID_Y_LEN) {
                plantGroups[i].forEach { it.draw(canvas) }
                zombieGroups[i].forEach { it.draw(canvas) }
                hypnoGroups[i].forEach { it.draw(canvas) }
                bulletGroups[i].forEach { it.draw(canvas) }
                zombieGroups[i].forEach { it.drawFreezeTrap(canvas) }
            }
            cars.forEach { it.draw(canvas) }
            headGroup.forEach { it.draw(canvas) }
            sunGroup.forEach { it.draw(canvas) }
            if (dragPlant) {
                if (hintPlant && hintImage != null) {
                    paint.alpha = 128
                    canvas.drawBitmap(
                        hintImage!!,
                        hintX - hintImage!!.width / 2f,
                        hintY - hintImage!!.height,
                        paint
                    )
                    paint.alpha = 255
                }
                mouseImage?.let {
                    canvas.drawBitmap(it, fingerX - it.width / 2f, fingerY - it.height / 2f, paint)
                }
            }
        }
    }
}
