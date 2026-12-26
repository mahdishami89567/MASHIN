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
    var badge=0
    private var lastBadge=""
    fun lettering(label:String){
        if(label==lastBadge)return
        lastBadge=label
        if(badge!=0)GLES20.glDeleteTextures(1,intArrayOf(badge),0)
        badge=0
        if(label.isBlank())return
        val b=Bitmap.createBitmap(512,128,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(b)
        canvas.drawColor(0xff171c24.toInt())
        val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            textAlign=Paint.Align.CENTER;typeface=Typeface.DEFAULT_BOLD;color=Color.WHITE;textSize=80f
        }
        pen.textSize*=minOf(1f,465f/pen.measureText(label).coerceAtLeast(1f))
        canvas.drawText(label,256f,64f-(pen.ascent()+pen.descent())/2,pen)
        pen.color=0xffffab23.toInt()
        canvas.drawRect(0f,117f,512f,128f,pen)
        badge=upload(b,false)
    }
    private fun photo(name:String)=assets.open("$name.jpg").use { android.graphics.BitmapFactory.decodeStream(it)!! }
    val parsLens=upload(parsOptics(),false)
    private fun parsOptics():Bitmap {
        val b=Bitmap.createBitmap(512,160,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xff333841.toInt())
        for(x in listOf(128f,302f)){
            p.shader=RadialGradient(x,80f,81f,intArrayOf(0xff202632.toInt(),0xff555962.toInt(),
                0xffffffff.toInt(),0xff757e89.toInt(),0xffeef3ff.toInt(),0xff464951.toInt()),
                floatArrayOf(0f,.26f,.34f,.53f,.86f,1f),Shader.TileMode.CLAMP)
            c.drawCircle(x,80f,81f,p)
        }
        p.shader=null
        p.color=0xffd58226.toInt()
        c.drawRoundRect(RectF(396f,10f,509f,150f),14f,14f,p)
        p.color=0x70ffffff
        p.strokeWidth=3f
        for(i in 0..512 step 9)c.drawLine(i.toFloat(),0f,i.toFloat(),160f,p)
        return b
    }
    val lamps405 = upload(photo("lamps405"),false)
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
    private fun instruments(warm:Boolean):Bitmap{
        val bmp=Bitmap.createBitmap(1024,432,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp)
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xff11151a.toInt())
        for(i in 0..1){
            val x=if(i==0)746f else 278f
            val y=216f
            p.shader=LinearGradient(x,8f,x,424f,0xffd0d5da.toInt(),0xff323338.toInt(),Shader.TileMode.CLAMP)
            c.drawCircle(x,y,210f,p)
            p.shader=RadialGradient(x,y,201f,0xff252c31.toInt(),0xff05080e.toInt(),Shader.TileMode.CLAMP)
            c.drawCircle(x,y,201f,p)
            p.shader=null
            val n=if(i==0)60 else 40
            val light=if(warm)0xffffd6a1.toInt() else 0xffc7f5ff.toInt()
            p.textAlign=Paint.Align.CENTER
            p.typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD)
            for(j in 0..n){
                val a=(136f+268f*j/n)*Math.PI/180
                val u=kotlin.math.cos(a).toFloat();val v=kotlin.math.sin(a).toFloat()
                val major=j%5==0
                val inner=if(major)160f else 178f
                p.color=if(i==1 && j>=33)0xffff4433.toInt() else light
                p.strokeWidth=if(major)6f else 2.8f
                c.drawLine(x+u*inner,y+v*inner,x+u*192f,y+v*192f,p)
                if(major){p.textSize=30f;c.drawText((if(i==0)j*4 else j/5).toString(),x+131*u,y+131*v+10f,p)}
            }
            p.textSize=22f;p.color=light
            c.drawText(if(i==0)"km/h" else "x1000",x,y+74f,p)
            p.color=if(warm)0xff73491a.toInt() else 0xff18404a.toInt()
            c.drawRoundRect(x-48f,y+92f,x+48f,y+134f,5f,5f,p)
            p.color=light;p.textSize=26f;c.drawText(if(i==0)"ABS" else "RPM",x,y+123f,p)
        }
        return bmp
    }
    val gauges=listOf(upload(instruments(false),false),upload(instruments(true),false))
    val workshop=upload(photo("workshop"),false)
    val garageFloorTex: Int
    val shopSigns: List<Int>
    val roadSignTex: List<Int>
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
        garageFloorTex = upload(createGarageFloorBitmap(), repeat = true)
        shopSigns = listOf(
            upload(createPersianSignBitmap("تعمیرگاه و تیونینگ", Color.parseColor("#C62828"), Color.WHITE), false),
            upload(createPersianSignBitmap("سوپرمارکت آزادی", Color.parseColor("#0D47A1"), Color.parseColor("#FFEB3B")), false),
            upload(createPersianSignBitmap("پمپ بنزین", Color.parseColor("#1B5E20"), Color.WHITE), false),
            upload(createPersianSignBitmap("نمایشگاه خودرو", Color.parseColor("#1C2530"), Color.parseColor("#FFB300")), false),
            upload(createPersianSignBitmap("نانوایی سنگک", Color.parseColor("#6D4C41"), Color.parseColor("#FFF8E1")), false),
            upload(createPersianSignBitmap("کارواش سریع", Color.parseColor("#006064"), Color.WHITE), false),
            upload(createPersianSignBitmap("بازار سپیدار", Color.parseColor("#643B2E"), Color.WHITE), false),
            upload(createPersianSignBitmap("محله بهاران", Color.parseColor("#315C42"), Color.WHITE), false),
            upload(createPersianSignBitmap("مجتمع تجاری", Color.parseColor("#263A59"), Color.WHITE), false),
            upload(createPersianSignBitmap("پارکینگ عمومی", Color.parseColor("#144D99"), Color.WHITE), false),
            upload(createPersianSignBitmap("محله لاله", Color.parseColor("#615B4B"), Color.WHITE), false),
            upload(createPersianSignBitmap("درمانگاه شبانه‌روزی", Color.parseColor("#F2F4F2"), Color.parseColor("#196F5C")), false),
            upload(createPersianSignBitmap("ایستگاه اتوبوس", Color.parseColor("#245180"), Color.WHITE), false),
        )
        roadSignTex = Streets.guides.map { upload(guideBitmap(it),false) }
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
        val size=1024
        val bmp=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        val rng=Random(97)
        val pixels=IntArray(size*size){i->
            val x=i%size;val y=i/size
            val r2=(x-512)*(x-512)+(y-512)*(y-512)
            val pool=(1f-r2/164000f).coerceIn(0f,1f)
            val v=27+(pool*52).toInt()+rng.nextInt(-6,7)-(if(x%128==0||y%128==0)15 else 0)
            Color.rgb(v,v+4,v+9)
        }
        bmp.setPixels(pixels,0,size,0,0,size,size)
        val c=Canvas(bmp)
        val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE}
        pen.color=0xff1b222b.toInt()
        pen.strokeWidth=6f
        c.drawCircle(512f,512f,192f,pen)
        pen.color=0xffb7babc.toInt()
        pen.strokeWidth=1f
        c.drawCircle(512f,512f,197f,pen)
        pen.color=0xffffb527.toInt()
        pen.strokeWidth=3.5f
        for(i in 0..3)c.drawArc(RectF(320f,320f,704f,704f),i*90f+9f,72f,false,pen)
        return bmp
    }

    private fun guideBitmap(g:Streets.Guide):Bitmap {
        if(g.type>=2)return regulationBitmap(g)
        val bmp=Bitmap.createBitmap(1024,256,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bmp)
        canvas.drawColor(if(g.type==1)0xff1a527a.toInt() else if(g.turn==0)0xff00684d.toInt() else 0xff114c87.toInt())
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            color=Color.WHITE
            strokeWidth=7f
            style=Paint.Style.STROKE
            typeface=Typeface.DEFAULT_BOLD
            textAlign=Paint.Align.CENTER
        }
        canvas.drawRoundRect(RectF(10f,10f,1014f,246f),22f,22f,p)
        p.style=Paint.Style.FILL
        if(g.type==1){
            p.textSize=140f
            p.textSize*=minOf(1f,915f/p.measureText(g.fa))
            canvas.drawText(g.fa,512f,128f-(p.ascent()+p.descent())/2,p)
            return bmp
        }
        val ax=if(g.turn==1)891f else 133f
        canvas.save()
        canvas.rotate(90f*g.turn,ax,128f)
        canvas.drawRect(ax-14,84f,ax+14,208f,p)
        canvas.drawPath(Path().apply{
            moveTo(ax,41f);lineTo(ax+69,116f);lineTo(ax-69,116f);close()
        },p)
        canvas.restore()
        val tx=if(g.turn==1)421f else 603f
        p.textSize=111f
        p.textSize*=minOf(1f,735f/p.measureText(g.fa))
        canvas.drawText(g.fa,tx,135f,p)
        p.textSize=59f
        canvas.drawText(g.en,tx,216f,p)
        return bmp
    }

    private fun regulationBitmap(g:Streets.Guide):Bitmap {
        val bmp=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp)
        c.drawColor(0xff30373a.toInt())
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            color=Color.WHITE;typeface=Typeface.DEFAULT_BOLD;textAlign=Paint.Align.CENTER
        }
        when(g.type){
            2 -> {
                val oct=Path().apply{
                    moveTo(78f,9f);lineTo(178f,9f);lineTo(247f,78f);lineTo(247f,178f)
                    lineTo(178f,247f);lineTo(78f,247f);lineTo(9f,178f);lineTo(9f,78f);close()
                }
                c.drawPath(oct,p)
                c.save();c.scale(.93f,.93f,128f,128f)
                p.color=0xffc52129.toInt();c.drawPath(oct,p);c.restore()
                p.color=Color.WHITE;p.textSize=74f;c.drawText(g.fa,128f,147f,p)
                p.textSize=41f;c.drawText("STOP",128f,192f,p)
            }
            3 -> {
                c.drawCircle(128f,128f,120f,p)
                p.color=0xffce212b.toInt();c.drawCircle(128f,128f,112f,p)
                p.color=Color.WHITE;c.drawCircle(128f,128f,91f,p)
                p.color=0xff202428.toInt();p.textSize=102f;c.drawText(g.fa,128f,128f-(p.ascent()+p.descent())/2,p)
            }
            4 -> {
                val tri=Path().apply{moveTo(128f,7f);lineTo(250f,239f);lineTo(6f,239f);close()}
                p.color=0xffce212b.toInt();c.drawPath(tri,p)
                c.save();c.scale(.8f,.8f,128f,162f);p.color=Color.WHITE;c.drawPath(tri,p);c.restore()
                p.color=0xff202428.toInt();c.drawRoundRect(RectF(80f,112f,176f,206f),37f,37f,p)
                p.color=Color.WHITE;c.drawRoundRect(RectF(100f,144f,156f,210f),18f,18f,p)
                p.color=0xff202428.toInt();p.textSize=24f;c.drawText("تونل",128f,229f,p)
            }
            else -> {
                p.color=0xff15569a.toInt();c.drawRoundRect(RectF(6f,6f,250f,250f),18f,18f,p)
                p.color=Color.WHITE;c.drawRoundRect(RectF(42f,27f,214f,166f),20f,20f,p)
                p.color=0xff15569a.toInt();c.drawRoundRect(RectF(58f,43f,198f,97f),8f,8f,p)
                c.drawCircle(78f,142f,12f,p);c.drawCircle(178f,142f,12f,p)
                p.color=Color.WHITE;p.textSize=43f;c.drawText(g.fa,128f,222f,p)
            }
        }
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
        val all = (listOf(workshop,parsLens,lamps405,skyTex, urbanTex, studioTex, softShadowTex, roadTex, sidewalkTex, grassTex, buildingDayTexA, buildingDayTexB, buildingNightTexA, buildingNightTexB, garageFloorTex, plateTex,badge) + roadSignTex + shopSigns + gauges)
            .filter { it != 0 }.toIntArray()
        GLES20.glDeleteTextures(all.size, all, 0)
    }
}
