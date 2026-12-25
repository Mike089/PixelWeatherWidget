package com.pixelweather.widget.art

import android.graphics.Bitmap
import android.graphics.Color
import com.pixelweather.widget.data.MarkerIcon

object PixelTextRenderer {
    private val glyphs: Map<Char, List<String>> = mapOf(
        '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
        '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
        '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to listOf("01110", "10000", "11110", "10001", "10001", "10001", "01110"),
        '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
        '-' to listOf("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
        '°' to listOf("01100", "10010", "01100", "00000", "00000", "00000", "00000")
    )

    fun renderTemperature(
        tempValue: Int,
        textColor: Int = Color.parseColor("#FFF4E6"),
        shadowColor: Int = Color.parseColor("#FF0B0E18"),
        pixelScale: Int = 14
    ): Bitmap {
        val text = "${tempValue}°"
        val charW = 5
        val charH = 7
        val spacing = 1
        val baseW = text.length * (charW + spacing) + 2
        val baseH = charH + 3

        val base = Bitmap.createBitmap(baseW, baseH, Bitmap.Config.ARGB_8888)

        text.forEachIndexed { idx, ch ->
            val pattern = glyphs[ch] ?: return@forEachIndexed
            val offsetX = idx * (charW + spacing) + 1
            val offsetY = 1
            // 1px dark outline + extra bottom-right drop shadow
            for (y in 0 until charH) {
                for (x in 0 until charW) {
                    if (pattern[y][x] == '1') {
                        for (dy in -1..1) {
                            for (dx in -1..1) {
                                if (dx == 0 && dy == 0) continue
                                base.setPixel(offsetX + x + dx, offsetY + y + dy, shadowColor)
                            }
                        }
                        if (offsetX + x + 1 in 0 until baseW && offsetY + y + 2 in 0 until baseH) {
                            base.setPixel(offsetX + x + 1, offsetY + y + 2, shadowColor)
                        }
                    }
                }
            }
            for (y in 0 until charH) {
                for (x in 0 until charW) {
                    if (pattern[y][x] == '1') {
                        base.setPixel(offsetX + x, offsetY + y, textColor)
                    }
                }
            }
        }

        val scaled = Bitmap.createScaledBitmap(base, baseW * pixelScale, baseH * pixelScale, false)
        base.recycle()
        return scaled
    }

    fun renderAnimatedTemperature(
        fromTemp: Int,
        toTemp: Int,
        progress: Float,
        textColor: Int = Color.parseColor("#FFF4E6"),
        shadowColor: Int = Color.parseColor("#FF0B0E18"),
        pixelScale: Int = 14
    ): Bitmap {
        val p = progress.coerceIn(0f, 1f)
        if (p >= 0.99f || fromTemp == toTemp) {
            return renderTemperature(toTemp, textColor, shadowColor, pixelScale)
        }

        val fromStr = "${fromTemp}°"
        val toStr = "${toTemp}°"
        val maxLen = maxOf(fromStr.length, toStr.length)
        val paddedFrom = fromStr.padStart(maxLen, ' ')
        val paddedTo = toStr.padStart(maxLen, ' ')

        val charW = 5
        val charH = 7
        val spacing = 1
        val baseW = maxLen * (charW + spacing) + 2
        val baseH = charH + 3
        val base = Bitmap.createBitmap(baseW, baseH, Bitmap.Config.ARGB_8888)

        val shiftPx = Math.round(p * (charH + 1))

        fun drawGlyphAt(ch: Char, offsetX: Int, offsetY: Int) {
            val pattern = glyphs[ch] ?: return
            for (y in 0 until charH) {
                val py = y + offsetY + 1
                if (py !in 1..charH) continue
                for (x in 0 until charW) {
                    if (pattern[y][x] == '1') {
                        val px = offsetX + x + 1
                        for (dy in -1..1) {
                            for (dx in -1..1) {
                                if (dx == 0 && dy == 0) continue
                                if (px + dx in 0 until baseW && py + dy in 0 until baseH) {
                                    base.setPixel(px + dx, py + dy, shadowColor)
                                }
                            }
                        }
                        if (px + 1 in 0 until baseW && py + 2 in 0 until baseH) {
                            base.setPixel(px + 1, py + 2, shadowColor)
                        }
                    }
                }
            }
            for (y in 0 until charH) {
                val py = y + offsetY + 1
                if (py !in 1..charH) continue
                for (x in 0 until charW) {
                    if (pattern[y][x] == '1') {
                        val px = offsetX + x + 1
                        if (px in 0 until baseW) {
                            base.setPixel(px, py, textColor)
                        }
                    }
                }
            }
        }

        for (idx in 0 until maxLen) {
            val offsetX = idx * (charW + spacing)
            val cFrom = paddedFrom[idx]
            val cTo = paddedTo[idx]
            if (cFrom == cTo) {
                drawGlyphAt(cTo, offsetX, 0)
            } else {
                drawGlyphAt(cFrom, offsetX, -shiftPx)
                drawGlyphAt(cTo, offsetX, (charH + 1) - shiftPx)
            }
        }

        val scaled = Bitmap.createScaledBitmap(base, baseW * pixelScale, baseH * pixelScale, false)
        base.recycle()
        return scaled
    }

    fun renderMarkerIcon(icon: MarkerIcon, pixelScale: Int = 3): Bitmap {
        val (pattern, color) = when (icon) {
            MarkerIcon.SUN -> listOf(
                "00100", "10101", "01110", "11111", "01110", "10101", "00100"
            ) to Color.parseColor("#FFE066")
            MarkerIcon.CLOUD -> listOf(
                "00000", "01100", "11110", "11111", "01110", "00000", "00000"
            ) to Color.parseColor("#D9E4EC")
            MarkerIcon.RAIN -> listOf(
                "00100", "00100", "01110", "11111", "11111", "01110", "00000"
            ) to Color.parseColor("#88D9E6")
            MarkerIcon.STORM -> listOf(
                "00110", "01100", "11111", "00110", "01100", "11000", "00000"
            ) to Color.parseColor("#FFE570")
            MarkerIcon.SNOW -> listOf(
                "10101", "01110", "11111", "01110", "10101", "00000", "00000"
            ) to Color.parseColor("#FFFFFF")
            MarkerIcon.MOON -> listOf(
                "00110", "01100", "11000", "11000", "11000", "01100", "00110"
            ) to Color.parseColor("#F5F3D7")
        }
        val base = Bitmap.createBitmap(5, 7, Bitmap.Config.ARGB_8888)
        for (y in 0 until 7) {
            for (x in 0 until 5) {
                if (pattern[y][x] == '1') base.setPixel(x, y, color)
            }
        }
        val scaled = Bitmap.createScaledBitmap(base, 5 * pixelScale, 7 * pixelScale, false)
        base.recycle()
        return scaled
    }

    /**
     * Pixel art loading spinner: 8 dots on a ring, a bright "head" with a fading tail
     * that rotates one position per step.
     */
    fun renderSpinnerIcon(
        step: Int,
        color: Int = Color.parseColor("#FFF4E6"),
        pixelScale: Int = 3
    ): Bitmap {
        val ring = listOf(3 to 0, 5 to 1, 6 to 3, 5 to 5, 3 to 6, 1 to 5, 0 to 3, 1 to 1)
        val base = Bitmap.createBitmap(7, 7, Bitmap.Config.ARGB_8888)
        val head = ((step % 8) + 8) % 8
        ring.forEachIndexed { idx, (x, y) ->
            val distance = (head - idx + 8) % 8
            val alpha = when (distance) {
                0 -> 255
                1 -> 190
                2 -> 120
                else -> 50
            }
            base.setPixel(x, y, Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
        }
        val scaled = Bitmap.createScaledBitmap(base, 7 * pixelScale, 7 * pixelScale, false)
        base.recycle()
        return scaled
    }

    fun renderRefreshIcon(
        color: Int = Color.parseColor("#FFF4E6"),
        pixelScale: Int = 3
    ): Bitmap {
        val pattern = listOf(
            "01110",
            "10001",
            "10011",
            "00000",
            "11001",
            "10001",
            "01110"
        )
        val base = Bitmap.createBitmap(5, 7, Bitmap.Config.ARGB_8888)
        for (y in 0 until 7) {
            for (x in 0 until 5) {
                if (pattern[y][x] == '1') base.setPixel(x, y, color)
            }
        }
        val scaled = Bitmap.createScaledBitmap(base, 5 * pixelScale, 7 * pixelScale, false)
        base.recycle()
        return scaled
    }
}
