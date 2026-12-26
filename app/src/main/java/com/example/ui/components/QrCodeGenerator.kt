package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Compact pure-Kotlin QR Code (Model 2, Byte mode, ECC Level L, Versions 1..5).
 * Produces standard scannable QR matrices with zero third-party dependencies.
 */
object QrCodeEncoder {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataBytes: Int,
        val ecBytes: Int,
        val alignments: IntArray
    )

    // Single-block ECC Level L specs (ISO/IEC 18004)
    private val specs = listOf(
        VersionSpec(1, 21, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, intArrayOf(6, 30))
    )

    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            gfExp[i] = gfExp[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsEncode(data: ByteArray, ecLen: Int): ByteArray {
        val gen = rsGeneratorPoly(ecLen)
        val buffer = IntArray(data.size + ecLen)
        for (i in data.indices) buffer[i] = data[i].toInt() and 0xFF
        for (i in data.indices) {
            val coef = buffer[i]
            if (coef != 0) {
                for (j in 1 until gen.size) {
                    buffer[i + j] = buffer[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return ByteArray(ecLen) { i -> buffer[data.size + i].toByte() }
    }

    fun encode(content: String): Array<BooleanArray> {
        val raw = content.toByteArray(Charsets.UTF_8)
        val spec = specs.firstOrNull { raw.size + 2 <= it.dataBytes }
            ?: specs.last()
        val payload = if (raw.size + 2 <= spec.dataBytes) raw else raw.copyOf(spec.dataBytes - 2)

        val bits = ArrayList<Boolean>(spec.dataBytes * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add(((value shr i) and 1) == 1)
            }
        }

        // Byte mode indicator 0100 + 8-bit character count (versions 1..9)
        appendBits(0b0100, 4)
        appendBits(payload.size, 8)
        for (b in payload) appendBits(b.toInt() and 0xFF, 8)

        val maxBits = spec.dataBytes * 8
        val termBits = minOf(4, maxBits - bits.size)
        repeat(termBits) { bits.add(false) }
        while (bits.size % 8 != 0) bits.add(false)

        val dataBytes = ByteArray(spec.dataBytes)
        val writtenBytes = bits.size / 8
        for (i in 0 until writtenBytes) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or if (bits[i * 8 + j]) 1 else 0
            }
            dataBytes[i] = v.toByte()
        }
        var padIndex = 0
        val padPatterns = intArrayOf(0xEC, 0x11)
        for (i in writtenBytes until spec.dataBytes) {
            dataBytes[i] = padPatterns[padIndex % 2].toByte()
            padIndex++
        }

        val ecBytes = rsEncode(dataBytes, spec.ecBytes)
        val allCodewords = dataBytes + ecBytes

        val size = spec.size
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y][x] = dark
                isFunction[y][x] = true
            }
        }

        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val xx = cx + dx
                    val yy = cy + dy
                    if (xx in 0 until size && yy in 0 until size) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(xx, yy, dist != 2 && dist != 4)
                    }
                }
            }
        }

        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 8 until size - 8) {
            setFunc(i, 6, i % 2 == 0)
            setFunc(6, i, i % 2 == 0)
        }

        // Alignment patterns
        val align = spec.alignments
        for (ay in align) {
            for (ax in align) {
                if ((ax == 6 && ay == 6) ||
                    (ax == 6 && ay == size - 7) ||
                    (ax == size - 7 && ay == 6)
                ) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(ax + dx, ay + dy, dist != 1)
                    }
                }
            }
        }

        // Reserve format info + dark module
        for (i in 0..8) {
            if (!isFunction[8][i]) setFunc(i, 8, false)
            if (!isFunction[i][8]) setFunc(8, i, false)
        }
        for (i in size - 8 until size) {
            setFunc(i, 8, false)
            setFunc(8, i, false)
        }
        setFunc(8, size - 8, true)

        // Place data bits in zig-zag columns
        var bitIdx = 0
        val totalBits = allCodewords.size * 8
        var upward = true
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right--
            for (step in 0 until size) {
                val y = if (upward) size - 1 - step else step
                for (colOff in 0..1) {
                    val x = right - colOff
                    if (!isFunction[y][x]) {
                        val dark = if (bitIdx < totalBits) {
                            val b = allCodewords[bitIdx / 8].toInt() and 0xFF
                            ((b shr (7 - (bitIdx % 8))) and 1) == 1
                        } else {
                            false
                        }
                        bitIdx++
                        // Apply mask pattern 0: (x + y) % 2 == 0
                        modules[y][x] = dark xor ((x + y) % 2 == 0)
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        // Format info for ECC L (01) + Mask 0 (000) -> BCH + XOR 0x5412 = 0x77C4
        val formatBits = 0x77C4
        for (i in 0..5) setFunc(8, i, ((formatBits shr i) and 1) == 1)
        setFunc(8, 7, ((formatBits shr 6) and 1) == 1)
        setFunc(8, 8, ((formatBits shr 7) and 1) == 1)
        setFunc(7, 8, ((formatBits shr 8) and 1) == 1)
        for (i in 9..14) setFunc(14 - i, 8, ((formatBits shr i) and 1) == 1)

        for (i in 0..7) setFunc(size - 1 - i, 8, ((formatBits shr i) and 1) == 1)
        for (i in 8..14) setFunc(8, size - 15 + i, ((formatBits shr i) and 1) == 1)

        return modules
    }
}

@Composable
fun QrCodeImage(
    content: String,
    modifier: Modifier = Modifier,
    padding: Dp = 12.dp,
    foreground: Color = Color(0xFF111111),
    background: Color = Color.White
) {
    val matrix = remember(content) { QrCodeEncoder.encode(content) }
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .padding(padding)
    ) {
        val count = matrix.size
        val moduleSize = minOf(size.width, size.height) / count
        val offsetX = (size.width - moduleSize * count) / 2f
        val offsetY = (size.height - moduleSize * count) / 2f
        for (y in 0 until count) {
            val row = matrix[y]
            for (x in 0 until count) {
                if (row[x]) {
                    drawRect(
                        color = foreground,
                        topLeft = Offset(offsetX + x * moduleSize, offsetY + y * moduleSize),
                        size = Size(moduleSize + 0.5f, moduleSize + 0.5f)
                    )
                }
            }
        }
    }
}
