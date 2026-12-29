package com.pixelweather.widget.art

import android.graphics.Bitmap
import android.graphics.Color
import com.pixelweather.widget.data.CityLandmark
import com.pixelweather.widget.data.SceneTheme
import com.pixelweather.widget.data.Season
import com.pixelweather.widget.data.WeatherState
import com.pixelweather.widget.data.WidgetWeatherData
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object PixelSceneRenderer {
    // Logical grid used by all scene drawing code
    private const val BASE_W = 160
    private const val BASE_H = 120

    private val bayer4x4 = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    fun render(
        state: WeatherState,
        frame: Int = 0,
        theme: SceneTheme = SceneTheme.COAST,
        cityName: String = "",
        season: Season = Season.current(),
        moonPhase: Float = WidgetWeatherData.moonPhaseFraction(),
        highRes: Boolean = false
    ): Bitmap {
        val detail = if (highRes) 4 else 3
        val scale = if (highRes) 2 else 1
        val fineW = BASE_W * detail
        val fineH = BASE_H * detail

        val p = PixelPalettes.forState(state)
        val pixels = IntArray(fineW * fineH)
        val horizonY = 74
        val fineHorizon = horizonY * detail

        // Fine-resolution pixel (small detail: stars, rain, dithering, reeds, branches)
        fun setFine(fx: Int, fy: Int, color: Int) {
            if (fx in 0 until fineW && fy in 0 until fineH) {
                pixels[fy * fineW + fx] = color
            }
        }

        fun fillFineRect(fx0: Int, fy0: Int, fw: Int, fh: Int, color: Int) {
            for (fy in fy0 until fy0 + fh) {
                for (fx in fx0 until fx0 + fw) setFine(fx, fy, color)
            }
        }

        // Logical pixel -> detail x detail block (keeps silhouettes & shapes)
        fun setPx(x: Int, y: Int, color: Int) {
            for (dy in 0 until detail) {
                for (dx in 0 until detail) setFine(x * detail + dx, y * detail + dy, color)
            }
        }

        fun fillRect(x0: Int, y0: Int, w: Int, h: Int, color: Int) {
            for (fy in (y0 * detail) until ((y0 + h) * detail)) {
                for (fx in (x0 * detail) until ((x0 + w) * detail)) setFine(fx, fy, color)
            }
        }

        // Circles computed at fine resolution for smoother rounded edges
        fun fillCircle(cx: Int, cy: Int, r: Int, color: Int) {
            val fcx = cx * detail + detail / 2
            val fcy = cy * detail + detail / 2
            val fr = r * detail
            for (fy in (fcy - fr)..(fcy + fr)) {
                for (fx in (fcx - fr)..(fcx + fr)) {
                    val dx = fx - fcx
                    val dy = fy - fcy
                    if (dx * dx + dy * dy <= fr * fr) setFine(fx, fy, color)
                }
            }
        }

        fun drawDitheredSun(cx: Int, cy: Int, coreR: Int, glowR: Int, coreColor: Int, glowColor: Int) {
            val fcx = cx * detail + detail / 2
            val fcy = cy * detail + detail / 2
            val fCore = coreR * detail
            val fGlow = glowR * detail
            for (fy in (fcy - fGlow)..(fcy + fGlow)) {
                for (fx in (fcx - fGlow)..(fcx + fGlow)) {
                    val dx = fx - fcx
                    val dy = fy - fcy
                    val distSq = dx * dx + dy * dy
                    if (distSq <= fCore * fCore) {
                        setFine(fx, fy, coreColor)
                    } else if (distSq <= fGlow * fGlow) {
                        val dist = kotlin.math.sqrt(distSq.toFloat())
                        val t = (dist - fCore) / (fGlow - fCore).coerceAtLeast(1)
                        val threshold = (bayer4x4[fy and 3][fx and 3] + 0.5f) / 16f
                        if (1f - t > threshold) setFine(fx, fy, glowColor)
                    }
                }
            }
        }

        // 1. Sky gradient with fine Bayer 4x4 dithering
        for (fy in 0 until fineHorizon) {
            val t = fy.toFloat() / fineHorizon
            for (fx in 0 until fineW) {
                val threshold = (bayer4x4[fy and 3][fx and 3] + 0.5f) / 16f
                val c = if (t < 0.5f) {
                    val localT = t * 2f
                    if (localT > threshold) p.skyMid else p.skyTop
                } else {
                    val localT = (t - 0.5f) * 2f
                    if (localT > threshold) p.skyLow else p.skyMid
                }
                setFine(fx, fy, c)
            }
        }

        // 2. Celestial & atmospheric sky elements
        val cloudDrift = (frame * 2) % BASE_W
        when (state) {
            WeatherState.DAWN_FOG -> {
                drawDitheredSun(42, 60, 8, 22, p.celestial, p.celestialGlow)
                for (fy in (62 * detail) until fineHorizon) {
                    val density = (fy - 62 * detail).toFloat() / (fineHorizon - 62 * detail)
                    for (fx in 0 until fineW) {
                        val threshold = (bayer4x4[fy and 3][(fx + frame) and 3] + 0.5f) / 16f
                        if (density * 0.8f + 0.2f > threshold) setFine(fx, fy, p.cloudOrFog)
                    }
                }
                val wingUp = (frame / 2) % 2 == 0
                drawFineBird(58 + frame, 34 - (frame % 2), detail, p.silhouette, wingUp, ::setFine)
                drawFineBird(70 + frame, 29 + (frame % 2), detail, p.silhouette, !wingUp, ::setFine)
                drawFineBird(80 + frame, 37 - (frame % 2), detail, p.silhouette, wingUp, ::setFine)
            }
            WeatherState.SUNNY -> {
                drawDitheredSun(116, 26, 7, 19, p.celestial, p.celestialGlow)
                drawFineCloud((52 + cloudDrift) % (BASE_W - 22), 26, detail, p.cloudOrFog, p.skyLow, ::fillFineRect)
                drawFineCloud((10 + cloudDrift / 2) % (BASE_W - 22), 40, detail, p.cloudOrFog, p.skyLow, ::fillFineRect)
                val wingUp = (frame / 2) % 2 == 0
                drawFineBird(34 + frame, 22, detail, p.silhouette, wingUp, ::setFine)
                drawFineBird(44 + frame, 25, detail, p.silhouette, !wingUp, ::setFine)
            }
            WeatherState.CLOUDY_WINDY -> {
                drawDitheredSun(118, 28, 5, 14, p.celestialGlow, p.cloudOrFog)
                drawFineCloud((14 + cloudDrift) % (BASE_W - 22), 24, detail, p.cloudOrFog, p.skyMid, ::fillFineRect)
                drawFineCloud((56 + cloudDrift) % (BASE_W - 22), 18, detail, p.cloudOrFog, p.skyMid, ::fillFineRect)
                drawFineCloud((98 + cloudDrift) % (BASE_W - 22), 28, detail, p.cloudOrFog, p.skyMid, ::fillFineRect)
                drawFineCloud((36 + cloudDrift / 2) % (BASE_W - 22), 38, detail, p.celestialGlow, p.skyLow, ::fillFineRect)
                val windShift = (frame * 6) % BASE_W
                listOf(28, 44, 56).forEachIndexed { idx, wy ->
                    val wx = (14 + idx * 45 + windShift) % (BASE_W - 22)
                    fillFineRect(wx * detail, wy * detail, 16 * detail, 1, p.cloudOrFog)
                    fillFineRect((wx + 4) * detail, (wy + 2) * detail, 10 * detail, 1, p.celestialGlow)
                }
            }
            WeatherState.SUNSET -> {
                drawDitheredSun(94, 62, 10, 26, p.celestial, p.celestialGlow)
                drawFineCloud((22 + cloudDrift / 2) % (BASE_W - 22), 34, detail, p.cloudOrFog, p.skyMid, ::fillFineRect)
                val wingUp = (frame / 2) % 2 == 0
                drawFineBird(46 + frame, 42, detail, p.silhouette, wingUp, ::setFine)
                drawFineBird(56 + frame, 45, detail, p.silhouette, !wingUp, ::setFine)
            }
            WeatherState.CLEAR_NIGHT -> {
                val stars = listOf(
                    18 to 14, 34 to 22, 52 to 12, 74 to 19, 88 to 10,
                    110 to 26, 134 to 15, 146 to 30, 64 to 34, 98 to 28,
                    26 to 36, 140 to 10, 78 to 8, 124 to 42
                )
                stars.forEachIndexed { idx, (sx, sy) ->
                    val fx = sx * detail
                    val fy = sy * detail
                    val twinkle = (idx + frame) % 4 == 0
                    setFine(fx, fy, p.celestial)
                    if (twinkle) {
                        setFine(fx - 1, fy, p.celestialGlow)
                        setFine(fx + 1, fy, p.celestialGlow)
                        setFine(fx, fy - 1, p.celestialGlow)
                        setFine(fx, fy + 1, p.celestialGlow)
                    }
                }
                for (i in 0 until 45) {
                    val fx = (i * 53 + 17) % fineW
                    val fy = (i * 29 + 11) % (fineHorizon - 30)
                    if ((i + frame / 3) % 5 != 0) setFine(fx, fy, p.celestialGlow)
                }
                if (frame % 12 in 2..5) {
                    val step = (frame % 12) - 2
                    val fx = (40 + step * 12) * detail
                    val fy = (14 + step * 4) * detail
                    for (k in 0 until 10) {
                        setFine(fx - k * 2, fy - k, if (k < 2) p.celestial else p.celestialGlow)
                    }
                }
                val cx = 46
                val cy = 24
                val r = 7
                drawDitheredSun(cx, cy, r, 16, p.celestial, p.celestialGlow)
                val illum = (1f - cos(moonPhase * 2.0 * Math.PI)).toFloat() / 2f
                if (illum < 0.92f) {
                    val isWaxing = moonPhase < 0.5f
                    val fr = r * detail
                    val fcx = cx * detail + detail / 2
                    val fcy = cy * detail + detail / 2
                    val shadowOffset = ((if (isWaxing) -1f else 1f) * (1f + illum * fr * 1.6f)).toInt()
                    for (fy in (fcy - fr)..(fcy + fr)) {
                        for (fx in (fcx - fr)..(fcx + fr)) {
                            val dx = fx - fcx
                            val dy = fy - fcy
                            if (dx * dx + dy * dy <= fr * fr) {
                                val sdx = fx - (fcx + shadowOffset)
                                if (sdx * sdx + dy * dy <= (fr + detail) * (fr + detail)) {
                                    setFine(fx, fy, p.skyTop)
                                }
                            }
                        }
                    }
                } else {
                    val fcx = cx * detail
                    val fcy = cy * detail
                    listOf(-4 to -3, 3 to 2, -2 to 5, 5 to -4).forEach { (dx, dy) ->
                        setFine(fcx + dx, fcy + dy, p.celestialGlow)
                        setFine(fcx + dx + 1, fcy + dy, p.celestialGlow)
                    }
                }
            }
            WeatherState.RAIN -> {
                drawFineCloud((18 + cloudDrift / 2) % (BASE_W - 22), 22, detail, p.cloudOrFog, p.waterLight, ::fillFineRect)
                drawFineCloud((72 + cloudDrift / 2) % (BASE_W - 22), 18, detail, p.cloudOrFog, p.waterLight, ::fillFineRect)
                drawFineCloud((112 + cloudDrift / 2) % (BASE_W - 22), 26, detail, p.cloudOrFog, p.waterLight, ::fillFineRect)
            }
            WeatherState.THUNDERSTORM -> {
                drawFineCloud((12 + cloudDrift / 2) % (BASE_W - 22), 18, detail, p.cloudOrFog, p.silhouette, ::fillFineRect)
                drawFineCloud((54 + cloudDrift / 2) % (BASE_W - 22), 14, detail, p.cloudOrFog, p.silhouette, ::fillFineRect)
                drawFineCloud((94 + cloudDrift / 2) % (BASE_W - 22), 20, detail, p.cloudOrFog, p.silhouette, ::fillFineRect)
                drawFineCloud((124 + cloudDrift / 2) % (BASE_W - 22), 16, detail, p.cloudOrFog, p.silhouette, ::fillFineRect)
                if (frame % 4 == 0 || frame % 4 == 2) {
                    val lx = if (frame % 4 == 0) 108 else 78
                    drawFineLightning(lx, 24, detail, p.celestial, ::setFine, ::fillFineRect)
                }
            }
            WeatherState.SNOW -> {
                drawFineCloud((20 + cloudDrift / 2) % (BASE_W - 22), 20, detail, p.cloudOrFog, p.skyMid, ::fillFineRect)
                drawFineCloud((80 + cloudDrift / 2) % (BASE_W - 22), 16, detail, p.cloudOrFog, p.skyMid, ::fillFineRect)
                drawFineCloud((118 + cloudDrift / 2) % (BASE_W - 22), 24, detail, p.cloudOrFog, p.skyMid, ::fillFineRect)
            }
        }

        // 3. Water / lower gradient with fine reflections
        val reflCenter = when (state) {
            WeatherState.DAWN_FOG -> 42
            WeatherState.SUNSET -> 94
            WeatherState.CLEAR_NIGHT -> 46
            WeatherState.THUNDERSTORM -> if (frame % 4 == 0) 108 else 78
            else -> 114
        }
        val fineReflCenter = reflCenter * detail
        for (fy in fineHorizon until fineH) {
            val depth = (fy - fineHorizon).toFloat() / (fineH - fineHorizon)
            val logicalY = fy.toFloat() / detail
            for (fx in 0 until fineW) {
                val threshold = (bayer4x4[fy and 3][fx and 3] + 0.5f) / 16f
                var color = if (depth > threshold) p.waterDeep else p.waterLight

                val waveShift = (sin((logicalY + frame) * 0.55) * 2.5 * detail).toInt()
                val halfWidth = (15 * detail * (1f - depth * 0.4f)).toInt().coerceAtLeast(3 * detail)
                if (abs(fx - (fineReflCenter + waveShift)) < halfWidth && ((fy + frame) % (detail + 1) == 0)) {
                    color = p.reflection
                }
                val waveRow = (fy + frame) % (detail * 4 + 1) == 0
                if (waveRow && ((fx / (detail * 3) + fy + frame) % 5 == 0)) {
                    color = p.waterLight
                }
                setFine(fx, fy, color)
            }
        }

        if (state == WeatherState.RAIN || state == WeatherState.THUNDERSTORM) {
            val ripples = listOf(42 to 90, 74 to 98, 108 to 88, 128 to 102, 58 to 106, 92 to 82)
            ripples.forEachIndexed { idx, (rx, ry) ->
                val phase = (frame + idx * 2) % 6
                val rxRad = (3 + phase * 2) * detail
                val ryRad = (1 + phase / 2) * detail
                val fcx = rx * detail
                val fcy = ry * detail
                for (dx in -rxRad..rxRad) {
                    val norm = dx.toFloat() / rxRad.coerceAtLeast(1)
                    val dy = Math.round(kotlin.math.sqrt((1f - norm * norm).coerceAtLeast(0f)) * ryRad)
                    setFine(fcx + dx, fcy + dy, p.reflection)
                    setFine(fcx + dx, fcy - dy, p.reflection)
                }
            }
        }

        // 4. Theme-specific landscape
        when (theme) {
            SceneTheme.LANDMARK -> {
                val landmark = CityLandmark.fromCity(cityName)
                if (landmark != null) {
                    drawLandmarkScene(landmark, state, frame, horizonY, p, ::setPx, ::fillRect)
                } else {
                    drawCityScene(state, frame, horizonY, p, ::setPx, ::fillRect)
                }
            }
            SceneTheme.COAST -> drawCoastScene(state, frame, horizonY, p, ::setPx, ::fillRect)
            SceneTheme.MOUNTAIN -> drawMountainScene(state, frame, horizonY, p, ::setPx, ::fillRect)
            SceneTheme.CITY -> drawCityScene(state, frame, horizonY, p, ::setPx, ::fillRect)
        }

        // 4b. Shimmering water reflection of silhouettes/lights above the horizon
        val reflMaxDepth = (32 * detail).coerceAtMost(fineH - fineHorizon - 1)
        for (dy in 1..reflMaxDepth) {
            val srcY = fineHorizon - dy
            val dstY = fineHorizon + dy
            if (srcY < 0 || dstY >= fineH) continue
            val waveDx = (sin((dstY.toFloat() / detail + frame) * 0.65) * 1.4 * detail).toInt()
            val fade = 1f - dy.toFloat() / reflMaxDepth
            for (fx in 0 until fineW) {
                val srcX = (fx + waveDx).coerceIn(0, fineW - 1)
                val srcCol = pixels[srcY * fineW + srcX]
                // Only reflect darker silhouettes or bright window/lamp lights (skip sky)
                if (srcCol == p.cliffNear || srcCol == p.cliffFar || srcCol == p.silhouette ||
                    srcCol == p.windowGlow || srcCol == p.lighthouseBody || srcCol == p.lighthouseStripe
                ) {
                    val dstIdx = dstY * fineW + fx
                    val waterCol = pixels[dstIdx]
                    if (waterCol != p.reflection && ((dy + fx + frame) % 3 != 0)) {
                        val blend = 0.42f * fade
                        val r = (Color.red(waterCol) * (1f - blend) + Color.red(srcCol) * blend).toInt()
                        val g = (Color.green(waterCol) * (1f - blend) + Color.green(srcCol) * blend).toInt()
                        val b = (Color.blue(waterCol) * (1f - blend) + Color.blue(srcCol) * blend).toInt()
                        pixels[dstIdx] = Color.rgb(r, g, b)
                    }
                }
            }
        }

        // 5. Fine-resolution foreground swaying reeds & seasonal accents
        drawForegroundReeds(frame, detail, fineW, fineH, p.silhouette, season, ::setFine)

        // 6. Weather precipitation overlays
        if (state == WeatherState.RAIN || state == WeatherState.THUNDERSTORM) {
            val dropCount = if (state == WeatherState.THUNDERSTORM) 105 else 80
            val offset = (frame * 5) % 16
            for (i in 0 until dropCount * 2) {
                val fx = (i * 37 + offset * detail) % fineW
                val fy = (i * 23 + offset * 4) % fineH
                for (k in 0 until (detail * 2 + 2)) {
                    val c = if (k < detail + 1) p.reflection else p.waterLight
                    setFine(fx - k / 2, fy + k, c)
                }
            }
        } else if (state == WeatherState.SNOW) {
            val offset = (frame * 3) % 16
            for (i in 0 until 160) {
                val fx = (i * 41 + ((i + frame) % 6) * detail) % fineW
                val fy = (i * 19 + offset * 4) % fineH
                setFine(fx, fy, p.celestial)
                if (i % 3 == 0) {
                    setFine(fx + 1, fy, p.celestial)
                    setFine(fx, fy + 1, p.celestial)
                    setFine(fx + 1, fy + 1, p.celestialGlow)
                }
            }
        }

        val base = Bitmap.createBitmap(fineW, fineH, Bitmap.Config.ARGB_8888)
        base.setPixels(pixels, 0, fineW, 0, 0, fineW, fineH)
        if (scale <= 1) return base
        val scaled = Bitmap.createScaledBitmap(base, fineW * scale, fineH * scale, false)
        base.recycle()
        return scaled
    }

    private fun drawLandmarkScene(
        landmark: CityLandmark,
        state: WeatherState,
        frame: Int,
        horizonY: Int,
        p: ScenePalette,
        setPx: (Int, Int, Int) -> Unit,
        fillRect: (Int, Int, Int, Int, Int) -> Unit
    ) {
        when (landmark) {
            CityLandmark.CDMX_ANGEL -> {
                // Reforma skyline + trees + Ángel de la Independencia
                listOf(Triple(10, 52, 16), Triple(30, 46, 14), Triple(114, 44, 18), Triple(136, 50, 16)).forEach { (bx, by, bw) ->
                    fillRect(bx, by, bw, horizonY - by, p.cliffFar)
                }
                drawPine(24, horizonY, 14, p.silhouette, fillRect)
                drawPine(132, horizonY, 14, p.silhouette, fillRect)
                // Stepped pedestal
                fillRect(68, horizonY - 6, 24, 6, p.cliffNear)
                fillRect(72, horizonY - 12, 16, 6, p.cliffNear)
                // Column
                fillRect(77, horizonY - 40, 6, 28, p.lighthouseBody)
                fillRect(76, horizonY - 42, 8, 2, p.celestialGlow)
                // Golden winged victory
                fillRect(78, horizonY - 48, 4, 6, p.windowGlow)
                setPx(76, horizonY - 46, p.celestial)
                setPx(77, horizonY - 47, p.celestial)
                setPx(83, horizonY - 46, p.celestial)
                setPx(82, horizonY - 47, p.celestial)
                fillRect(0, horizonY, BASE_W, 3, p.silhouette)
            }
            CityLandmark.MORELIA_AQUEDUCT -> {
                // Distant hills + colonial tower + pink-stone aqueduct arches
                for (x in 0 until BASE_W) {
                    val h = horizonY - 8 - (sin(x * 0.05) * 4).toInt()
                    for (y in h until horizonY) setPx(x, y, p.cliffFar)
                }
                // Cathedral tower silhouette on left
                fillRect(18, 40, 10, horizonY - 40, p.cliffNear)
                fillRect(20, 32, 6, 8, p.cliffNear)
                fillRect(22, 26, 2, 6, p.silhouette)
                fillRect(21, 44, 4, 4, p.windowGlow)
                // Aqueduct wall & arches across horizon
                fillRect(0, 52, BASE_W, 5, p.lighthouseBody)
                fillRect(0, 51, BASE_W, 1, p.lighthouseStripe)
                for (ax in 6 until BASE_W step 18) {
                    fillRect(ax, 57, 6, horizonY - 57, p.lighthouseBody)
                    fillRect(ax + 1, 57, 4, horizonY - 57, p.cliffNear)
                    // Arch lantern glow
                    if (state != WeatherState.SUNNY) {
                        setPx(ax + 9, 59, p.windowGlow)
                    }
                }
                fillRect(0, horizonY, BASE_W, 3, p.silhouette)
            }
            CityLandmark.PARICUTIN_VOLCANO -> {
                // Paricutín volcanic cone + smoking crater + buried church steeple
                for (x in 20..128) {
                    val dist = abs(x - 74)
                    val topY = if (dist < 6) 30 else 30 + (dist - 6) * 4 / 5
                    if (topY < horizonY) {
                        for (y in topY until horizonY) setPx(x, y, p.cliffNear)
                        if (state == WeatherState.SNOW && topY < 42) setPx(x, topY, p.celestial)
                    }
                }
                // Crater glow + rising volcanic smoke
                fillRect(70, 29, 8, 2, p.lighthouseStripe)
                val sOff = frame % 4
                fillRect(72 + sOff / 2, 25 - sOff, 4, 3, p.cloudOrFog)
                fillRect(74 + sOff, 21 - sOff, 3, 2, p.celestialGlow)
                // San Juan Parangaricutiro church steeple in foreground
                fillRect(114, 52, 14, horizonY - 52, p.cliffFar)
                fillRect(118, 42, 6, 10, p.silhouette)
                fillRect(120, 36, 2, 6, p.silhouette)
                fillRect(120, 46, 2, 3, p.windowGlow)
                drawPine(14, horizonY, 15, p.silhouette, fillRect)
                drawPine(24, horizonY, 12, p.silhouette, fillRect)
            }
            CityLandmark.CHICHEN_ITZA -> {
                // El Castillo stepped pyramid + tropical palms
                for (step in 0 until 9) {
                    val w = 64 - step * 6
                    val x = 80 - w / 2
                    val y = horizonY - 3 - step * 4
                    fillRect(x, y, w, 4, if (step % 2 == 0) p.cliffNear else p.cliffFar)
                }
                // Temple at top
                fillRect(71, horizonY - 45, 18, 7, p.lighthouseBody)
                fillRect(77, horizonY - 42, 6, 4, p.windowGlow)
                // Central staircase
                for (s in 0 until 9) {
                    fillRect(76, horizonY - 3 - s * 4, 8, 4, p.lighthouseBody)
                }
                drawPine(18, horizonY, 16, p.silhouette, fillRect)
                drawPine(28, horizonY, 13, p.silhouette, fillRect)
                drawPine(136, horizonY, 16, p.silhouette, fillRect)
            }
            CityLandmark.PARIS_EIFFEL -> {
                // Parisian rooftops + Eiffel Tower
                listOf(Triple(0, 58, 32), Triple(34, 62, 24), Triple(102, 60, 26), Triple(130, 56, 30)).forEach { (bx, by, bw) ->
                    fillRect(bx, by, bw, horizonY - by, p.cliffFar)
                }
                // Tower base legs
                fillRect(62, horizonY - 12, 8, 12, p.silhouette)
                fillRect(90, horizonY - 12, 8, 12, p.silhouette)
                fillRect(66, horizonY - 16, 28, 4, p.silhouette)
                // Mid section
                fillRect(71, horizonY - 30, 18, 14, p.cliffNear)
                fillRect(75, horizonY - 27, 10, 8, p.skyLow)
                fillRect(72, horizonY - 32, 16, 3, p.silhouette)
                // Upper spire
                fillRect(76, horizonY - 48, 8, 16, p.silhouette)
                fillRect(78, horizonY - 56, 4, 8, p.silhouette)
                fillRect(79, horizonY - 62, 2, 6, p.silhouette)
                if (frame % 2 == 0) setPx(79, horizonY - 63, p.windowGlow)
                // Sparkling tower lights
                if (state != WeatherState.SUNNY) {
                    setPx(75 + (frame % 3) * 3, horizonY - 20, p.celestial)
                    setPx(78, horizonY - 40 - (frame % 4) * 2, p.celestial)
                }
                fillRect(0, horizonY, BASE_W, 3, p.silhouette)
            }
            CityLandmark.NYC_LIBERTY -> {
                // Manhattan skyline in distance + Statue of Liberty
                listOf(Triple(6, 48, 12), Triple(20, 38, 14), Triple(36, 52, 12), Triple(110, 42, 14), Triple(128, 34, 16), Triple(146, 50, 14)).forEach { (bx, by, bw) ->
                    fillRect(bx, by, bw, horizonY - by, p.cliffFar)
                }
                // Pedestal
                fillRect(70, horizonY - 16, 20, 16, p.cliffNear)
                fillRect(72, horizonY - 20, 16, 4, p.lighthouseBody)
                // Statue robe & head
                fillRect(75, horizonY - 38, 10, 18, p.waterLight)
                fillRect(78, horizonY - 43, 4, 5, p.waterLight)
                // Crown spikes
                setPx(77, horizonY - 44, p.celestial)
                setPx(80, horizonY - 45, p.celestial)
                setPx(82, horizonY - 44, p.celestial)
                // Raised torch arm + flame
                fillRect(85, horizonY - 48, 2, 12, p.waterLight)
                fillRect(84, horizonY - 51, 4, 3, p.windowGlow)
                if (frame % 2 == 0) setPx(85, horizonY - 52, p.celestial)
            }
            CityLandmark.LONDON_BIG_BEN -> {
                // Parliament + Elizabeth Tower (Big Ben)
                fillRect(18, 54, 72, horizonY - 54, p.cliffFar)
                // Big Ben tower
                fillRect(96, 26, 16, horizonY - 26, p.cliffNear)
                fillRect(95, 24, 18, 3, p.silhouette)
                // Clock face
                fillRect(99, 30, 10, 10, p.windowGlow)
                fillRect(103, 32, 2, 4, p.silhouette)
                fillRect(103, 35, 4, 1, p.silhouette)
                // Spire
                for (i in 0..8) {
                    fillRect(98 + i / 2, 24 - i, 12 - i, 1, p.silhouette)
                }
                fillRect(0, horizonY, BASE_W, 3, p.silhouette)
            }
            CityLandmark.TOKYO_FUJI -> {
                // Symmetrical Mt. Fuji + 5-story Pagoda
                for (x in 10..110) {
                    val dist = abs(x - 56)
                    val topY = if (dist < 10) 28 else 28 + (dist - 10) * 3 / 4
                    if (topY < horizonY) {
                        for (y in topY until horizonY) {
                            setPx(x, y, if (y < 42) p.celestialGlow else p.cliffFar)
                        }
                    }
                }
                // 5-story pagoda on right
                for (story in 0 until 5) {
                    val sy = horizonY - 8 - story * 8
                    val sw = 18 - story * 2
                    val sx = 126 - sw / 2
                    fillRect(sx + 2, sy, sw - 4, 6, p.cliffNear)
                    fillRect(sx, sy - 2, sw, 2, p.silhouette)
                }
                fillRect(125, horizonY - 52, 2, 10, p.silhouette)
            }
            CityLandmark.ROME_COLOSSEUM -> {
                // Colosseum tiered arches
                fillRect(30, 40, 100, horizonY - 40, p.lighthouseBody)
                fillRect(88, 34, 42, 6, p.cliffNear)
                for (tier in 0 until 3) {
                    val ty = 44 + tier * 10
                    for (ax in 36..120 step 10) {
                        fillRect(ax, ty, 5, 7, if (state != WeatherState.SUNNY) p.windowGlow else p.silhouette)
                    }
                }
                drawPine(16, horizonY, 18, p.silhouette, fillRect)
                drawPine(144, horizonY, 18, p.silhouette, fillRect)
            }
            CityLandmark.MADRID_PUERTA -> {
                // Puerta de Alcalá triple arch
                fillRect(34, 44, 92, horizonY - 44, p.lighthouseBody)
                fillRect(32, 42, 96, 3, p.cliffNear)
                fillRect(68, 34, 24, 8, p.lighthouseBody)
                // 3 main arches + 2 side doors
                listOf(42, 58, 75, 94, 110).forEachIndexed { idx, ax ->
                    val aw = if (idx in 1..3) 10 else 6
                    val ah = if (idx == 2) 22 else 18
                    fillRect(ax, horizonY - ah, aw, ah, p.cliffNear)
                }
                drawPine(16, horizonY, 15, p.silhouette, fillRect)
                drawPine(142, horizonY, 15, p.silhouette, fillRect)
            }
            CityLandmark.RIO_CHRIST -> {
                // Corcovado mountain + Christ the Redeemer
                for (x in 30..130) {
                    val dist = abs(x - 80)
                    val topY = 44 + dist * 2 / 3
                    if (topY < horizonY) {
                        for (y in topY until horizonY) setPx(x, y, p.cliffNear)
                    }
                }
                // Statue pedestal & figure with outstretched arms
                fillRect(76, 36, 8, 8, p.cliffFar)
                fillRect(78, 22, 4, 14, p.lighthouseBody)
                fillRect(66, 25, 28, 3, p.lighthouseBody)
                fillRect(79, 19, 2, 3, p.lighthouseBody)
            }
        }
    }

    private fun drawCoastScene(
        state: WeatherState,
        frame: Int,
        horizonY: Int,
        p: ScenePalette,
        setPx: (Int, Int, Int) -> Unit,
        fillRect: (Int, Int, Int, Int, Int) -> Unit
    ) {
        for (x in 118 until BASE_W) {
            val h = 74 - ((x - 118) / 3).coerceAtMost(12)
            for (y in h until horizonY + 4) setPx(x, y, p.cliffFar)
        }

        for (x in 0..54) {
            val cliffTop = if (x < 34) 58 else 58 + (x - 34)
            for (y in cliffTop until 84) setPx(x, y, p.cliffNear)
            if (state == WeatherState.SNOW && x < 42) {
                setPx(x, cliffTop, p.celestial)
            }
        }

        fillRect(26, 30, 8, 28, p.lighthouseBody)
        fillRect(26, 38, 8, 5, p.lighthouseStripe)
        fillRect(26, 48, 8, 5, p.lighthouseStripe)
        fillRect(25, 25, 10, 5, p.silhouette)
        fillRect(27, 26, 6, 3, p.windowGlow)
        fillRect(26, 23, 8, 2, p.silhouette)
        fillRect(28, 21, 4, 2, p.silhouette)
        fillRect(29, 34, 2, 3, p.windowGlow)
        fillRect(29, 44, 2, 3, p.windowGlow)

        if (state == WeatherState.CLEAR_NIGHT || state == WeatherState.RAIN || state == WeatherState.THUNDERSTORM) {
            val beamReach = 34 + (frame % 4) * 5
            val beamSlope = (frame % 3) - 1
            for (dx in 1..beamReach) {
                val spread = dx / 7
                for (dy in -spread..spread) {
                    val bx = 33 + dx
                    val by = 27 + dy + (dx * beamSlope) / 14
                    if (((bx + by + frame) and 1) == 0) {
                        setPx(bx, by, p.windowGlow)
                    }
                }
            }
        }

        drawPine(8, 58, 16, p.silhouette, fillRect)
        drawPine(16, 58, 13, p.silhouette, fillRect)
        drawPine(40, 64, 11, p.silhouette, fillRect)

        val boatX = 70 + (frame % 4) * 2
        val boatY = 88 + (frame % 2)
        fillRect(boatX, boatY, 14, 3, p.silhouette)
        fillRect(boatX + 2, boatY + 3, 10, 1, p.silhouette)
        fillRect(boatX + 6, boatY - 8, 1, 8, p.silhouette)
        for (i in 0..6) {
            fillRect(boatX + 7, boatY - 7 + i, (i / 2) + 1, 1, p.lighthouseBody)
        }

        for (x in 0..42) {
            val top = 96 + (x / 2)
            for (y in top until BASE_H) setPx(x, y, p.silhouette)
        }
        drawPine(10, 104, 18, p.silhouette, fillRect)
        for (x in 126 until BASE_W) {
            val top = 114 - ((x - 126) / 2)
            for (y in top until BASE_H) setPx(x, y, p.silhouette)
        }
    }

    private fun drawMountainScene(
        state: WeatherState,
        frame: Int,
        horizonY: Int,
        p: ScenePalette,
        setPx: (Int, Int, Int) -> Unit,
        fillRect: (Int, Int, Int, Int, Int) -> Unit
    ) {
        // Distant mountain range with snow caps
        val peaks = listOf(28 to 34, 72 to 26, 122 to 32)
        for (x in 0 until BASE_W) {
            var topY = horizonY
            peaks.forEach { (px, py) ->
                val candidate = py + abs(x - px) * 2 / 3
                if (candidate < topY) topY = candidate
            }
            for (y in topY until horizonY + 2) {
                val isCap = y < topY + 6 && (state == WeatherState.SNOW || y < 34)
                setPx(x, y, if (isCap) p.celestialGlow else p.cliffFar)
            }
        }

        // Midground ridge on left & right
        for (x in 0..64) {
            val top = 56 + (x / 4)
            for (y in top until 82) setPx(x, y, p.cliffNear)
            if (state == WeatherState.SNOW) setPx(x, top, p.celestial)
        }
        for (x in 105 until BASE_W) {
            val top = 74 - ((x - 105) / 4)
            for (y in top until 82) setPx(x, y, p.cliffNear)
            if (state == WeatherState.SNOW) setPx(x, top, p.celestial)
        }

        // Cozy alpine cabin on left ridge
        fillRect(22, 50, 14, 10, p.lighthouseBody)
        for (i in 0..7) {
            fillRect(21 + i, 50 - i, 16 - i * 2, 1, p.lighthouseStripe)
        }
        if (state == WeatherState.SNOW) {
            for (i in 0..7) setPx(21 + i, 50 - i, p.celestial)
        }
        fillRect(25, 53, 3, 3, p.windowGlow)
        fillRect(31, 53, 3, 4, p.silhouette)
        // Chimney + rising animated smoke puffs
        fillRect(32, 41, 2, 5, p.silhouette)
        val smokeStep = frame % 4
        fillRect(33 + smokeStep / 2, 39 - smokeStep, 2, 2, p.cloudOrFog)
        fillRect(35 + smokeStep, 36 - smokeStep, 2, 1, p.celestialGlow)
        setPx(37 + smokeStep, 33 - smokeStep, p.cloudOrFog)

        // Pine forest
        listOf(8 to 60, 15 to 61, 42 to 66, 50 to 69, 128 to 68, 138 to 65, 148 to 62).forEach { (px, py) ->
            drawPine(px, py, 14, p.silhouette, fillRect)
        }

        // Foreground shore
        for (x in 0..38) {
            val top = 98 + (x / 2)
            for (y in top until BASE_H) setPx(x, y, p.silhouette)
        }
        drawPine(12, 106, 17, p.silhouette, fillRect)
        for (x in 122 until BASE_W) {
            val top = 116 - ((x - 122) / 2)
            for (y in top until BASE_H) setPx(x, y, p.silhouette)
        }
    }

    private fun drawCityScene(
        state: WeatherState,
        frame: Int,
        horizonY: Int,
        p: ScenePalette,
        setPx: (Int, Int, Int) -> Unit,
        fillRect: (Int, Int, Int, Int, Int) -> Unit
    ) {
        // Distant skyline
        val farBuildings = listOf(
            Triple(6, 46, 14), Triple(24, 38, 12), Triple(42, 48, 16),
            Triple(66, 32, 14), Triple(88, 42, 16), Triple(112, 36, 14),
            Triple(134, 44, 16)
        )
        farBuildings.forEach { (bx, topY, bw) ->
            fillRect(bx, topY, bw, horizonY - topY, p.cliffFar)
        }

        // Foreground buildings with lit windows
        val nearBuildings = listOf(
            Triple(0, 52, 18), Triple(16, 42, 16), Triple(34, 56, 14),
            Triple(56, 40, 18), Triple(78, 48, 16), Triple(102, 34, 18),
            Triple(124, 50, 18), Triple(144, 44, 16)
        )
        val isLit = state != WeatherState.SUNNY
        nearBuildings.forEachIndexed { bIdx, (bx, topY, bw) ->
            fillRect(bx, topY, bw, horizonY - topY + 2, p.cliffNear)
            for (wy in (topY + 4) until (horizonY - 3) step 5) {
                for (wx in (bx + 3) until (bx + bw - 3) step 4) {
                    val lit = isLit && ((wx + wy + bIdx) % 3 != 0)
                    val wColor = if (lit) p.windowGlow else p.silhouette
                    fillRect(wx, wy, 2, 2, wColor)
                }
            }
        }

        // Skyscraper antenna with blinking beacon
        fillRect(110, 24, 1, 10, p.silhouette)
        if (frame % 2 == 0) setPx(110, 23, p.lighthouseStripe)

        // Cable-stayed bridge in midground (inspired by coastal city skylines)
        val bridgeY = horizonY - 12
        fillRect(0, bridgeY, BASE_W, 2, p.silhouette)
        listOf(52, 108).forEach { pylonX ->
            fillRect(pylonX, horizonY - 34, 3, 34, p.cliffNear)
            for (k in 1..18) {
                setPx(pylonX - k, horizonY - 32 + k, p.cliffFar)
                setPx(pylonX + 2 + k, horizonY - 32 + k, p.cliffFar)
            }
        }

        // Waterfront promenade & moving commuter train
        fillRect(0, horizonY, BASE_W, 4, p.silhouette)
        for (lx in 10 until BASE_W step 28) {
            fillRect(lx, horizonY - 4, 1, 4, p.silhouette)
            setPx(lx, horizonY - 5, p.windowGlow)
        }
        val trainBaseX = (frame * 9) % (BASE_W + 60) - 50
        for (car in 0 until 4) {
            val cx = trainBaseX + car * 14
            fillRect(cx, horizonY - 6, 12, 5, p.lighthouseBody)
            fillRect(cx, horizonY - 3, 12, 1, p.lighthouseStripe)
            fillRect(cx + 2, horizonY - 5, 2, 2, p.windowGlow)
            fillRect(cx + 6, horizonY - 5, 2, 2, p.windowGlow)
            fillRect(cx + 9, horizonY - 5, 2, 2, p.windowGlow)
        }

        // Lower foreground embankment
        for (x in 0 until BASE_W) {
            if (x < 28 || x > 132) {
                fillRect(x, 104, 1, BASE_H - 104, p.silhouette)
            }
        }
    }

    private fun drawPine(
        cx: Int,
        baseY: Int,
        height: Int,
        color: Int,
        fillRect: (Int, Int, Int, Int, Int) -> Unit
    ) {
        for (row in 0 until height) {
            val tierFactor = if (row > 2 && row % 4 == 0) -1 else 0
            val halfW = ((row * 5) / height + tierFactor).coerceAtLeast(0)
            fillRect(cx - halfW, baseY - height + row, halfW * 2 + 1, 1, color)
        }
    }

    private fun drawFineLightning(
        x: Int,
        y: Int,
        detail: Int,
        color: Int,
        setFine: (Int, Int, Int) -> Unit,
        fillFineRect: (Int, Int, Int, Int, Int) -> Unit
    ) {
        val fx = x * detail
        val fy = y * detail
        val t = (detail / 2).coerceAtLeast(1)
        fillFineRect(fx, fy, t + 1, 8 * detail, color)
        fillFineRect(fx - 3 * detail, fy + 8 * detail, 4 * detail, t + 1, color)
        fillFineRect(fx - 3 * detail, fy + 9 * detail, t + 1, 10 * detail, color)
        fillFineRect(fx - 5 * detail, fy + 19 * detail, 3 * detail, t, color)
        for (k in 0 until 4 * detail) {
            setFine(fx - 5 * detail - k / 2, fy + 20 * detail + k, color)
        }
    }

    private fun drawFineCloud(
        x: Int,
        y: Int,
        detail: Int,
        color: Int,
        shadeColor: Int,
        fillFineRect: (Int, Int, Int, Int, Int) -> Unit
    ) {
        val fx = x * detail
        val fy = y * detail
        fillFineRect(fx + 6 * detail, fy - 2 * detail, 8 * detail, 2 * detail, color)
        fillFineRect(fx + 4 * detail, fy, 13 * detail, 3 * detail, color)
        fillFineRect(fx, fy + 3 * detail, 22 * detail, 4 * detail, color)
        fillFineRect(fx + detail, fy + 6 * detail, 20 * detail, 1, shadeColor)
    }

    private fun drawForegroundReeds(
        frame: Int,
        detail: Int,
        fineW: Int,
        fineH: Int,
        color: Int,
        season: Season,
        setFine: (Int, Int, Int) -> Unit
    ) {
        val accentColor = when (season) {
            Season.SPRING -> Color.parseColor("#FFB7C5")
            Season.SUMMER -> Color.parseColor("#3E7A5A")
            Season.AUTUMN -> Color.parseColor("#D97A38")
            Season.WINTER -> Color.parseColor("#DCEBF5")
        }
        val sway = when (frame % 4) {
            1 -> 1
            3 -> -1
            else -> 0
        }
        val step = (detail + 1).coerceAtLeast(3)
        for (fx in 0 until fineW step step) {
            val logicalX = fx / detail
            val edgeH = when {
                logicalX < 30 || logicalX > 130 -> (10 + (logicalX % 7)) * detail
                else -> (4 + ((logicalX * 3) % 6)) * detail
            }
            val topY = fineH - edgeH
            for (fy in topY until fineH) {
                val distFromTop = fy - topY
                val lean = if (distFromTop < edgeH / 2) sway * (1 + distFromTop / detail) else 0
                setFine(fx + lean, fy, color)
                if (fy > fineH - 4 * detail) setFine(fx + 1, fy, color)
            }
            if (logicalX % 11 == 0 && edgeH >= 8 * detail) {
                setFine(fx + sway, topY - 1, accentColor)
                setFine(fx + sway, topY - 2, accentColor)
            } else if (logicalX % 9 == 0 && season != Season.SUMMER) {
                setFine(fx + sway, topY, accentColor)
            }
        }
    }

    private fun drawFineBird(
        x: Int,
        y: Int,
        detail: Int,
        color: Int,
        wingUp: Boolean,
        setFine: (Int, Int, Int) -> Unit
    ) {
        val wx = (x % BASE_W) * detail
        val wy = y * detail
        val wyOffset = if (wingUp) -detail else detail
        setFine(wx - 2 * detail, wy + wyOffset, color)
        setFine(wx - detail, wy, color)
        setFine(wx, wy + detail / 2, color)
        setFine(wx + detail, wy, color)
        setFine(wx + 2 * detail, wy + wyOffset, color)
    }
}
