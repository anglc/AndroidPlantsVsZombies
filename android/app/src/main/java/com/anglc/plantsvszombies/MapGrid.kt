package com.anglc.plantsvszombies

import kotlin.random.Random

class MapGrid(val width: Int, val height: Int) {
    private val map = Array(height) { IntArray(width) { C.MAP_EMPTY } }

    fun isValid(mapX: Int, mapY: Int) =
        mapX in 0 until width && mapY in 0 until height

    fun isMovable(mapX: Int, mapY: Int) = map[mapY][mapX] == C.MAP_EMPTY

    fun getMapIndex(x: Int, y: Int): Pair<Int, Int> {
        val gx = (x - C.MAP_OFFSET_X) / C.GRID_X_SIZE
        val gy = (y - C.MAP_OFFSET_Y) / C.GRID_Y_SIZE
        return gx to gy
    }

    fun getMapGridPos(mapX: Int, mapY: Int): Pair<Int, Int> {
        val x = mapX * C.GRID_X_SIZE + C.GRID_X_SIZE / 2 + C.MAP_OFFSET_X
        val y = mapY * C.GRID_Y_SIZE + C.GRID_Y_SIZE / 5 * 3 + C.MAP_OFFSET_Y
        return x to y
    }

    fun setMapGridType(mapX: Int, mapY: Int, type: Int) {
        if (isValid(mapX, mapY)) map[mapY][mapX] = type
    }

    fun getRandomMapIndex(): Pair<Int, Int> =
        Random.nextInt(width) to Random.nextInt(height)

    fun showPlant(x: Int, y: Int): Pair<Int, Int>? {
        val (mapX, mapY) = getMapIndex(x, y)
        return if (isValid(mapX, mapY) && isMovable(mapX, mapY)) {
            getMapGridPos(mapX, mapY)
        } else null
    }
}
