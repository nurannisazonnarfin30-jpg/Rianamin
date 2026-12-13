package com.example.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1..9)
 * so QRIS merchant payloads render as crisp, scannable QR codes offline with zero native deps.
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val maxBytes: Int,
        val dataCodewords: Int,
        val numBlocks: Int,
        val eccPerBlock: Int,
        val alignCenters: IntArray
    )

    private val VERSIONS = listOf(
        VersionSpec(1, 21, 17, 19, 1, 7, intArrayOf()),
        VersionSpec(2, 25, 32, 34, 1, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 53, 55, 1, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 78, 80, 1, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 106, 108, 1, 26, intArrayOf(6, 30)),
        VersionSpec(6, 41, 134, 136, 2, 18, intArrayOf(6, 34)),
        VersionSpec(7, 45, 154, 156, 2, 20, intArrayOf(6, 22, 38)),
        VersionSpec(8, 49, 192, 194, 2, 24, intArrayOf(6, 24, 42)),
        VersionSpec(9, 53, 230, 232, 2, 30, intArrayOf(6, 26, 46))
    )

    // GF(256) with primitive polynomial 0x11D
    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsRemainder(data: IntArray, eccLen: Int): IntArray {
        val gen = rsGeneratorPoly(eccLen)
        val res = IntArray(eccLen)
        for (b in data) {
            val factor = b xor res[0]
            System.arraycopy(res, 1, res, 0, eccLen - 1)
            res[eccLen - 1] = 0
            for (j in 0 until eccLen) {
                res[j] = res[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return res
    }

    fun encodeMatrix(content: String): Array<BooleanArray> {
        val rawBytes = content.toByteArray(StandardCharsets.UTF_8)
        val trimmedBytes = if (rawBytes.size > 230) rawBytes.copyOf(230) else rawBytes
        val spec = VERSIONS.first { trimmedBytes.size <= it.maxBytes }

        // 1. Encode data bits (Byte mode 0100 + 8-bit char count + payload + terminator + pad)
        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }
        appendBits(0b0100, 4)
        appendBits(trimmedBytes.size, 8)
        for (b in trimmedBytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val maxDataBits = spec.dataCodewords * 8
        val terminatorLen = minOf(4, maxDataBits - bits.size)
        repeat(terminatorLen) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val dataBytes = IntArray(spec.dataCodewords)
        var byteIdx = 0
        for (i in 0 until bits.size step 8) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or bits[i + j]
            }
            dataBytes[byteIdx++] = v
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (byteIdx < spec.dataCodewords) {
            dataBytes[byteIdx++] = padBytes[padIdx % 2]
            padIdx++
        }

        // 2. Split blocks and compute RS ECC
        val blockSize = spec.dataCodewords / spec.numBlocks
        val blocks = Array(spec.numBlocks) { b ->
            dataBytes.copyOfRange(b * blockSize, (b + 1) * blockSize)
        }
        val eccBlocks = Array(spec.numBlocks) { b ->
            rsRemainder(blocks[b], spec.eccPerBlock)
        }

        val allCodewords = ArrayList<Int>(spec.dataCodewords + spec.numBlocks * spec.eccPerBlock)
        for (i in 0 until blockSize) {
            for (b in 0 until spec.numBlocks) allCodewords.add(blocks[b][i])
        }
        for (i in 0 until spec.eccPerBlock) {
            for (b in 0 until spec.numBlocks) allCodewords.add(eccBlocks[b][i])
        }

        // 3. Build function patterns
        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunc = Array(n) { BooleanArray(n) }

        fun setFunc(r: Int, c: Int, black: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = black
                isFunc[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r in 0 until n && c in 0 until n) {
                        val inOuter = dr in 0..6 && dc in 0..6
                        val onBorder = dr == 0 || dr == 6 || dc == 0 || dc == 6
                        val inInner = dr in 2..4 && dc in 2..4
                        setFunc(r, c, inOuter && (onBorder || inInner))
                    }
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Alignment patterns
        for (cy in spec.alignCenters) {
            for (cx in spec.alignCenters) {
                if ((cy <= 8 && cx <= 8) || (cy <= 8 && cx >= n - 9) || (cy >= n - 9 && cx <= 8)) {
                    continue
                }
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val black = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                        setFunc(cy + dr, cx + dc, black)
                    }
                }
            }
        }

        // Timing patterns
        for (i in 8 until n - 8) {
            val black = (i % 2 == 0)
            if (!isFunc[6][i]) setFunc(6, i, black)
            if (!isFunc[i][6]) setFunc(i, 6, black)
        }

        // Dark module + reserve format info areas
        setFunc(n - 8, 8, true)
        for (i in 0..8) {
            if (i != 6) {
                isFunc[8][i] = true
                isFunc[i][8] = true
            }
        }
        for (i in n - 8 until n) {
            isFunc[8][i] = true
            if (i > n - 8) isFunc[i][8] = true
        }
        if (spec.version >= 7) {
            for (r in 0..5) {
                for (c in n - 11..n - 9) {
                    isFunc[r][c] = true
                    isFunc[c][r] = true
                }
            }
            // Version info bits for v7..9
            val verBits = when (spec.version) {
                7 -> 0x07C94
                8 -> 0x085BC
                else -> 0x09A99
            }
            for (i in 0 until 18) {
                val bit = ((verBits ushr i) and 1) == 1
                val a = n - 11 + (i % 3)
                val b = i / 3
                modules[b][a] = bit
                modules[a][b] = bit
            }
        }

        // 4. Place data bits zig-zag with Mask 0 ((r + c) % 2 == 0) — crisp and standard
        val mask = 0
        var bitStreamIdx = 0
        val totalCodeBits = allCodewords.size * 8
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until n) {
                val row = if (upward) n - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunc[row][c]) {
                        var bit = false
                        if (bitStreamIdx < totalCodeBits) {
                            val cw = allCodewords[bitStreamIdx ushr 3]
                            val bShift = 7 - (bitStreamIdx and 7)
                            bit = ((cw ushr bShift) and 1) == 1
                            bitStreamIdx++
                        }
                        if ((row + c) % 2 == 0) bit = !bit
                        modules[row][c] = bit
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // 5. Write format info for ECC Level L (01) + Mask 0 (000) -> 0b01000 -> BCH 111011111000100
        val formatBits = 0b111011111000100
        for (i in 0 until 15) {
            val bit = ((formatBits ushr i) and 1) == 1
            // Vertical
            when {
                i < 6 -> modules[i][8] = bit
                i < 8 -> modules[i + 1][8] = bit
                else -> modules[n - 15 + i][8] = bit
            }
            // Horizontal
            when {
                i < 8 -> modules[8][n - 1 - i] = bit
                i < 9 -> modules[8][7] = bit
                else -> modules[8][14 - i] = bit
            }
        }

        return modules
    }

    fun renderQrBitmap(
        content: String,
        pixelSize: Int = 512,
        darkColor: Color = Color(0xFF0F3D3E),
        lightColor: Color = Color.White
    ): ImageBitmap {
        val matrix = encodeMatrix(content.ifBlank { "KAS-LINE-82" })
        val n = matrix.size
        val quiet = 3
        val totalModules = n + quiet * 2
        val scale = maxOf(1, pixelSize / totalModules)
        val imgSize = totalModules * scale

        val darkArgb = darkColor.toArgb()
        val lightArgb = lightColor.toArgb()
        val pixels = IntArray(imgSize * imgSize) { lightArgb }

        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c]) {
                    val startY = (r + quiet) * scale
                    val startX = (c + quiet) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * imgSize
                        for (dx in 0 until scale) {
                            pixels[rowOffset + startX + dx] = darkArgb
                        }
                    }
                }
            }
        }

        val bitmap = android.graphics.Bitmap.createBitmap(
            pixels,
            imgSize,
            imgSize,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        return bitmap.asImageBitmap()
    }
}
