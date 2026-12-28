package com.pilsacoach.app.core.skeleton

/**
 * 0(배경) / 1(전경) 이진 픽셀 그리드. JVM 단위 테스트가 가능하도록 Android 의존성을 두지 않는다.
 */
class BinaryGrid(
    val width: Int,
    val height: Int,
    val pixels: ByteArray = ByteArray(width * height),
) {
    init {
        require(width > 0 && height > 0) { "Grid dimensions must be positive" }
        require(pixels.size == width * height) { "Pixel array size mismatch" }
    }

    fun inBounds(x: Int, y: Int): Boolean = x in 0 until width && y in 0 until height

    fun get(x: Int, y: Int): Int {
        if (!inBounds(x, y)) return 0
        return pixels[y * width + x].toInt() and 1
    }

    fun set(x: Int, y: Int, value: Int) {
        if (!inBounds(x, y)) return
        pixels[y * width + x] = if (value != 0) 1 else 0
    }

    fun isForeground(x: Int, y: Int): Boolean = get(x, y) == 1

    fun copy(): BinaryGrid = BinaryGrid(width, height, pixels.copyOf())

    fun foregroundCount(): Int {
        var count = 0
        for (p in pixels) {
            if ((p.toInt() and 1) == 1) count++
        }
        return count
    }

    /** (x, y)의 8-연결 전경 이웃 개수. 경계 밖은 0으로 취급한다. */
    fun count8Neighbors(x: Int, y: Int): Int {
        var count = 0
        for (dy in -1..1) {
            for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                count += get(x + dx, y + dy)
            }
        }
        return count
    }

    /** (x, y)의 8-연결 전경 이웃 좌표 목록. */
    fun foreground8Neighbors(x: Int, y: Int): List<Pair<Int, Int>> {
        val result = ArrayList<Pair<Int, Int>>(8)
        for (dy in -1..1) {
            for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = x + dx
                val ny = y + dy
                if (isForeground(nx, ny)) {
                    result.add(nx to ny)
                }
            }
        }
        return result
    }
}
