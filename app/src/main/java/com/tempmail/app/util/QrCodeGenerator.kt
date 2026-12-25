package com.tempmail.app.util

/**
 * Compact pure-Kotlin QR Code matrix generator (Byte mode, EC Level L, Versions 1..4)
 * so email addresses can be shared via real scannable QR codes with zero extra dependencies.
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val totalCodewords: Int,
        val ecCodewords: Int,
        val dataCodewords: Int,
        val alignmentCenter: Int?,
    )

    private val VERSIONS = listOf(
        VersionSpec(version = 1, size = 21, totalCodewords = 26, ecCodewords = 7, dataCodewords = 19, alignmentCenter = null),
        VersionSpec(version = 2, size = 25, totalCodewords = 44, ecCodewords = 10, dataCodewords = 34, alignmentCenter = 18),
        VersionSpec(version = 3, size = 29, totalCodewords = 70, ecCodewords = 15, dataCodewords = 55, alignmentCenter = 22),
        VersionSpec(version = 4, size = 33, totalCodewords = 100, ecCodewords = 20, dataCodewords = 80, alignmentCenter = 26),
    )

    fun encode(text: String): Array<BooleanArray> {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val spec = VERSIONS.firstOrNull { bytes.size + 2 <= it.dataCodewords } ?: VERSIONS.last()
        val payloadBytes = if (bytes.size + 2 <= spec.dataCodewords) {
            bytes
        } else {
            bytes.copyOf(spec.dataCodewords - 2)
        }

        val data = encodeDataCodewords(payloadBytes, spec.dataCodewords)
        val ec = reedSolomon(data, spec.ecCodewords)
        val allBytes = data + ec

        val size = spec.size
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        placeFinder(modules, isFunction, 0, 0)
        placeFinder(modules, isFunction, size - 7, 0)
        placeFinder(modules, isFunction, 0, size - 7)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            setFunction(modules, isFunction, i, 6, dark)
            setFunction(modules, isFunction, 6, i, dark)
        }

        // Alignment pattern (Versions 2..4)
        spec.alignmentCenter?.let { center ->
            placeAlignment(modules, isFunction, center, center)
        }

        // Dark module
        setFunction(modules, isFunction, 8, 4 * spec.version + 9, true)

        // Reserve format info areas
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in 0..7) {
            isFunction[8][size - 1 - i] = true
            isFunction[size - 1 - i][8] = true
        }

        // Place data bits in zigzag order
        var bitIndex = 0
        val totalBits = allBytes.size * 8
        var x = size - 1
        var upward = true
        while (x > 0) {
            if (x == 6) x--
            for (step in 0 until size) {
                val y = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val col = x - dx
                    if (!isFunction[y][col]) {
                        val bit = if (bitIndex < totalBits) {
                            val b = allBytes[bitIndex ushr 3].toInt() and 0xFF
                            ((b ushr (7 - (bitIndex and 7))) and 1) == 1
                        } else {
                            false
                        }
                        bitIndex++
                        // Apply mask pattern 0: (y + col) % 2 == 0
                        val masked = if ((y + col) % 2 == 0) !bit else bit
                        modules[y][col] = masked
                    }
                }
            }
            upward = !upward
            x -= 2
        }

        // Write format information for EC Level L (01) + Mask 0 (000) -> 0b111011111000100
        placeFormatBits(modules, size, 0b111011111000100)
        return modules
    }

    private fun setFunction(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        x: Int,
        y: Int,
        dark: Boolean,
    ) {
        if (y in modules.indices && x in modules[0].indices) {
            modules[y][x] = dark
            isFunction[y][x] = true
        }
    }

    private fun placeFinder(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        startX: Int,
        startY: Int,
    ) {
        for (dy in -1..7) {
            for (dx in -1..7) {
                val x = startX + dx
                val y = startY + dy
                if (y !in modules.indices || x !in modules[0].indices) continue
                val inBox = dx in 0..6 && dy in 0..6
                val isBorder = dx == 0 || dx == 6 || dy == 0 || dy == 6
                val isCenter = dx in 2..4 && dy in 2..4
                val dark = inBox && (isBorder || isCenter)
                setFunction(modules, isFunction, x, y, dark)
            }
        }
    }

    private fun placeAlignment(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        cx: Int,
        cy: Int,
    ) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                setFunction(modules, isFunction, cx + dx, cy + dy, dist != 1)
            }
        }
    }

    private fun placeFormatBits(modules: Array<BooleanArray>, size: Int, formatBits: Int) {
        for (i in 0..5) {
            modules[8][i] = ((formatBits ushr (14 - i)) and 1) == 1
        }
        modules[8][7] = ((formatBits ushr 8) and 1) == 1
        modules[8][8] = ((formatBits ushr 7) and 1) == 1
        modules[7][8] = ((formatBits ushr 6) and 1) == 1
        for (i in 9..14) {
            modules[14 - i][8] = ((formatBits ushr (14 - i)) and 1) == 1
        }
        for (i in 0..7) {
            modules[size - 1 - i][8] = ((formatBits ushr (14 - i)) and 1) == 1
        }
        for (i in 8..14) {
            modules[8][size - 15 + i] = ((formatBits ushr (14 - i)) and 1) == 1
        }
    }

    private fun encodeDataCodewords(bytes: ByteArray, capacity: Int): ByteArray {
        val bits = StringBuilder(capacity * 8)
        // Byte mode indicator: 0100
        bits.append("0100")
        // Character count (8 bits for versions 1..9)
        bits.append(bytes.size.toString(2).padStart(8, '0'))
        for (b in bytes) {
            bits.append((b.toInt() and 0xFF).toString(2).padStart(8, '0'))
        }
        // Terminator (up to 4 zero bits)
        val remaining = capacity * 8 - bits.length
        bits.append("0".repeat(minOf(4, remaining.coerceAtLeast(0))))
        // Pad to byte boundary
        while (bits.length % 8 != 0) bits.append('0')

        val out = ByteArray(capacity)
        var i = 0
        while (i * 8 < bits.length && i < capacity) {
            out[i] = bits.substring(i * 8, i * 8 + 8).toInt(2).toByte()
            i++
        }
        var padToggle = true
        while (i < capacity) {
            out[i] = (if (padToggle) 0xEC else 0x11).toByte()
            padToggle = !padToggle
            i++
        }
        return out
    }

    private fun reedSolomon(data: ByteArray, ecCount: Int): ByteArray {
        val generator = computeGenerator(ecCount)
        val result = IntArray(ecCount)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor result[0]
            System.arraycopy(result, 1, result, 0, ecCount - 1)
            result[ecCount - 1] = 0
            for (j in 0 until ecCount) {
                result[j] = result[j] xor gfMultiply(generator[j], factor)
            }
        }
        return ByteArray(ecCount) { result[it].toByte() }
    }

    private fun computeGenerator(degree: Int): IntArray {
        var result = IntArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            val next = IntArray(degree)
            for (j in 0 until degree) {
                next[j] = gfMultiply(result[j], root)
                if (j + 1 < degree) {
                    next[j] = next[j] xor result[j + 1]
                }
            }
            result = next
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var a = x
        var b = y
        var z = 0
        repeat(8) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor ((b ushr 7) and 1) * a
            b = (b shl 1) and 0xFF
        }
        return z and 0xFF
    }
}
