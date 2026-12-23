package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

class ProceduralTextures(private val assets:android.content.res.AssetManager) {
    private fun photo(name:String)=assets.open("$name.jpg").use { android.graphics.BitmapFactory.decodeStream(it)!! }
    val skyTex = upload(photo("skidpan"),true)
    val urbanTex = upload(photo("urban_street_01"),true)
    val studioTex = upload(photo("studio_small_08"),true)
    val softShadowTex: Int
    val roadTex: Int
    val sidewalkTex: Int
    val grassTex: Int
    val buildingDayTexA: Int
    val buildingDayTexB: Int
    val buildingNightTexA: Int
    val buildingNightTexB: Int
    val garageFloorTex: Int
    val shopSigns: List<Int>
    val roadSignTex: Int
    var plateTex: Int = 0
        private set

    init {
        softShadowTex = upload(createShadowBitmap(), repeat = false)
        roadTex = upload(createAsphaltBitmap(), repeat = true)
        sidewalkTex = upload(createSidewalkBitmap(), repeat = true)
        grassTex = upload(createGrassBitmap(), repeat = true)
        buildingDayTexA = upload(photo("facade"), repeat = true)
        buildingDayTexB = upload(photo("shops"), repeat = true)
        buildingNightTexA = upload(createBuildingBitmap(true, 0), repeat = true)
        buildingNightTexB = upload(createBuildingBitmap(true, 1), repeat = true)
        garageFloorTex = upload(createGarageFloorBitmap(), repeat = false)
        shopSigns = listOf(
            upload(createPersianSignBitmap("تعمیرگاه و تیونینگ", Color.parseColor("#C62828"), Color.WHITE), false),
            upload(createPersianSignBitmap("سوپرمارکت آزادی", Color.parseColor("#0D47A1"), Color.parseColor("#FFEB3B")), false),
            upload(createPersianSignBitmap("پمپ بنزین", Color.parseColor("#1B5E20"), Color.WHITE), false),
            upload(createPersianSignBitmap("نمایشگاه خودرو", Color.parseColor("#1C2530"), Color.parseColor("#FFB300")), false),
            upload(createPersianSignBitmap("نانوایی سنگک", Color.parseColor("#6D4C41"), Color.parseColor("#FFF8E1")), false),
            upload(createPersianSignBitmap("کارواش سریع", Color.parseColor("#006064"), Color.WHITE), false),
        )
        roadSignTex = upload(createPersianSignBitmap("بلوار آزادی • میدان ولیعصر", Color.parseColor("#1565C0"), Color.WHITE), false)
        updatePlateTexture("۱۱", "ب", "۳۴۵", "۱۱")
    }

    fun updatePlateTexture(left: String, letter: String, mid: String, city: String) {
        if (plateTex != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(plateTex), 0)
        }
        plateTex = upload(createIranianPlateBitmap(left, letter, mid, city), repeat = false)
    }

    private fun upload(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        val wrap = if (repeat && (bitmap.width and (bitmap.width - 1)) == 0 && (bitmap.height and (bitmap.height - 1)) == 0) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        val pot = (bitmap.width and (bitmap.width - 1)) == 0 && (bitmap.height and (bitmap.height - 1)) == 0
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, if (pot) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        if (pot) GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        bitmap.recycle()
        return id
    }

    private fun createShadowBitmap(): Bitmap {
        val n = 128
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val data = IntArray(n*n)
        for (y in 0 until n) for (x in 0 until n) {
            val dx = kotlin.math.abs((x + 0.5f) / n * 2f - 1f)
            val dy = kotlin.math.abs((y + 0.5f) / n * 2f - 1f)
            val d = kotlin.math.sqrt(dx*dx*dx*dx + dy*dy*dy*dy)
            val t = ((1f - d) / 0.62f).coerceIn(0f,1f)
            data[y*n+x] = Color.argb((255 * t*t*(3f-2f*t)).toInt(), 0, 0, 0)
        }
        bmp.setPixels(data,0,n,0,0,n,n)
        return bmp
    }

    private fun createAsphaltBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(46, 50, 56))
        val p = Paint()
        val tile=photo("asphalt_02")
        c.drawBitmap(tile,null,android.graphics.Rect(0,0,size,size),Paint(Paint.FILTER_BITMAP_FLAG))
        tile.recycle()
        c.drawColor(Color.argb(44,14,18,23))
        // Subtle tire wear tracks
        p.color = Color.argb(36, 20, 22, 26)
        c.drawRect(size * 0.17f, 0f, size * 0.33f, size.toFloat(), p)
        c.drawRect(size * 0.67f, 0f, size * 0.83f, size.toFloat(), p)
        // Edge white solid lines
        p.color = Color.rgb(225, 228, 232)
        c.drawRect(8f, 0f, 18f, size.toFloat(), p)
        c.drawRect(size - 18f, 0f, size - 8f, size.toFloat(), p)
        // Center dashed yellow line
        p.color = Color.rgb(245, 195, 55)
        c.drawRect(size * 0.5f - 6f, 36f, size * 0.5f + 6f, size * 0.44f, p)
        c.drawRect(size * 0.5f - 6f, size * 0.56f, size * 0.5f + 6f, size - 36f, p)
        return bmp
    }

    private fun createSidewalkBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(155, 152, 146))
        val p = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.rgb(112, 108, 102) }
        val step = 64
        for (x in 0..size step step) c.drawLine(x.toFloat(), 0f, x.toFloat(), size.toFloat(), p)
        for (y in 0..size step step) c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
        val rng = Random(13)
        p.style = Paint.Style.FILL
        for (i in 0 until 800) {
            val v = rng.nextInt(130, 175)
            p.color = Color.argb(60, v, v, v)
            val x = rng.nextFloat() * size; val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 3f, y + 3f, p)
        }
        return bmp
    }

    private fun createGrassBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 98, 52))
        val p = Paint()
        val rng = Random(99)
        for (i in 0 until 2000) {
            val g = rng.nextInt(82, 132)
            p.color = Color.rgb((g * 0.62f).toInt(), g, (g * 0.48f).toInt())
            val x = rng.nextFloat() * size; val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 4f, y + 4f, p)
        }
        return bmp
    }

    private fun createBuildingBitmap(night: Boolean, variant: Int): Bitmap {
        val w = 256; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wallColor = if (variant == 0) {
            if (night) Color.rgb(62, 60, 58) else Color.rgb(208, 198, 184)
        } else {
            if (night) Color.rgb(52, 58, 66) else Color.rgb(186, 192, 198)
        }
        c.drawColor(wallColor)
        val p = Paint()
        // Subtle floor ledges
        val rows = 4; val cols = 4
        val cellW = w / cols; val cellH = h / rows
        val rng = Random(100 + variant * 17)
        for (row in 0 until rows) {
            p.color = if (night) Color.rgb(42, 42, 46) else Color.rgb(155, 148, 138)
            c.drawRect(0f, (row * cellH).toFloat(), w.toFloat(), row * cellH + 5f, p)
            for (col in 0 until cols) {
                val wx = col * cellW + 12f
                val wy = row * cellH + 14f
                val ww = cellW - 24f
                val wh = cellH - 26f
                // Window frame
                p.color = if (night) Color.rgb(30, 32, 36) else Color.rgb(95, 98, 102)
                c.drawRect(wx - 2f, wy - 2f, wx + ww + 2f, wy + wh + 2f, p)
                // Glass
                val lit = night && rng.nextFloat() > 0.42f
                p.color = when {
                    lit -> if (rng.nextFloat() > 0.35f) Color.rgb(255, 224, 150) else Color.rgb(200, 232, 255)
                    night -> Color.rgb(34, 42, 56)
                    else -> Color.rgb(88, 118, 145)
                }
                c.drawRect(wx, wy, wx + ww, wy + wh, p)
                if (!night) {
                    // Reflection diagonal
                    p.color = Color.argb(65, 220, 240, 255)
                    c.drawRect(wx, wy, wx + ww * 0.4f, wy + wh * 0.55f, p)
                }
                // Mullion
                p.color = Color.rgb(55, 58, 62)
                c.drawRect(wx + ww * 0.5f - 1.5f, wy, wx + ww * 0.5f + 1.5f, wy + wh, p)
            }
        }
        return bmp
    }

    private fun createGarageFloorBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint().apply {
            shader = RadialGradient(
                size / 2f, size / 2f, size / 2f,
                intArrayOf(Color.rgb(44, 52, 64), Color.rgb(22, 27, 35), Color.rgb(10, 13, 18)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bg)
        val ring = Paint().apply {
            style = Paint.Style.STROKE
            isAntiAlias = true
        }
        ring.strokeWidth = 6f; ring.color = Color.argb(180, 229, 57, 53)
        c.drawCircle(size / 2f, size / 2f, size * 0.41f, ring)
        ring.strokeWidth = 2f; ring.color = Color.argb(110, 255, 255, 255)
        c.drawCircle(size / 2f, size / 2f, size * 0.36f, ring)
        ring.strokeWidth = 2f; ring.color = Color.argb(70, 0, 229, 255)
        c.drawCircle(size / 2f, size / 2f, size * 0.46f, ring)
        return bmp
    }

    private fun createPersianSignBitmap(text: String, bgColor: Int, textColor: Int): Bitmap {
        val w = 512; val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), bgColor, darken(bgColor, 0.72f), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val border = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 8f; color = textColor }
        c.drawRect(6f, 6f, w - 6f, h - 6f, border)
        val tp = Paint().apply {
            color = textColor
            textSize = 46f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        c.drawText(text, w / 2f, h / 2f + 16f, tp)
        return bmp
    }

    private fun createIranianPlateBitmap(left: String, letter: String, mid: String, city: String): Bitmap {
        val w = 512; val h = 112
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(245, 245, 248))
        val p = Paint().apply { isAntiAlias = true }
        // Left blue Iran stripe
        p.color = Color.rgb(18, 60, 148)
        c.drawRect(0f, 0f, 68f, h.toFloat(), p)
        // Small flag tri-color band
        p.color = Color.rgb(35, 159, 64); c.drawRect(14f, 16f, 54f, 26f, p)
        p.color = Color.WHITE; c.drawRect(14f, 26f, 54f, 36f, p)
        p.color = Color.rgb(218, 0, 0); c.drawRect(14f, 36f, 54f, 46f, p)
        p.color = Color.WHITE; p.textSize = 18f; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        c.drawText("I.R.", 34f, 74f, p)
        c.drawText("IRAN", 34f, 96f, p)

        // Outer border & right divider
        p.style = Paint.Style.STROKE; p.strokeWidth = 6f; p.color = Color.rgb(24, 24, 28)
        c.drawRect(3f, 3f, w - 3f, h - 3f, p)
        c.drawLine(398f, 0f, 398f, h.toFloat(), p)

        // Main plate digits
        p.style = Paint.Style.FILL; p.color = Color.rgb(18, 20, 24)
        p.textSize = 64f; p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER
        c.drawText(left, 128f, 78f, p)
        p.textSize = 58f
        c.drawText(letter, 212f, 74f, p)
        p.textSize = 64f
        c.drawText(mid, 322f, 78f, p)

        // City code box
        p.textSize = 22f
        c.drawText("ایران", 455f, 34f, p)
        p.textSize = 56f
        c.drawText(city, 455f, 88f, p)
        return bmp
    }

    private fun darken(color: Int, factor: Float): Int = Color.rgb(
        (Color.red(color) * factor).toInt().coerceIn(0, 255),
        (Color.green(color) * factor).toInt().coerceIn(0, 255),
        (Color.blue(color) * factor).toInt().coerceIn(0, 255),
    )

    fun dispose() {
        val all = (listOf(skyTex, urbanTex, studioTex, softShadowTex, roadTex, sidewalkTex, grassTex, buildingDayTexA, buildingDayTexB, buildingNightTexA, buildingNightTexB, garageFloorTex, roadSignTex, plateTex) + shopSigns)
            .filter { it != 0 }.toIntArray()
        GLES20.glDeleteTextures(all.size, all, 0)
    }
}
