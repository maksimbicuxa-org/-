package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

class ProceduralTextures {
    var wallConcrete = 0
    var wallSteel = 0
    var floorWet = 0
    var ceilingSlab = 0
    var furnace = 0
    var pillar = 0
    var fuseBox = 0
    var locker = 0
    var exitGate = 0
    var softGlow = 0

    fun initAll() {
        wallConcrete = upload(createConcreteWallBitmap())
        wallSteel = upload(createSteelWallBitmap())
        floorWet = upload(createWetFloorBitmap())
        ceilingSlab = upload(createCeilingBitmap())
        furnace = upload(createFurnaceBitmap())
        pillar = upload(createPillarBitmap())
        fuseBox = upload(createFuseBoxBitmap())
        locker = upload(createLockerBitmap())
        exitGate = upload(createExitGateBitmap())
        softGlow = upload(createSoftGlowBitmap(), clamp = true)
    }

    private fun upload(bitmap: Bitmap, clamp: Boolean = false): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            if (clamp) GLES20.GL_LINEAR else GLES20.GL_LINEAR_MIPMAP_LINEAR
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (clamp) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        if (!clamp) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }
        bitmap.recycle()
        return id
    }

    private fun createConcreteWallBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(1301)

        // Upper weathered grey concrete
        p.shader = LinearGradient(0f, 0f, 0f, s.toFloat(), Color.rgb(68, 74, 76), Color.rgb(42, 48, 50), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        p.shader = null

        // Soviet teal-green lower painted dado band (Alien: Isolation retro industrial vibe)
        p.color = Color.rgb(34, 62, 60)
        c.drawRect(0f, s * 0.56f, s.toFloat(), s.toFloat(), p)

        // Yellow / black hazard stripe along dado edge
        c.save()
        c.clipRect(0f, s * 0.52f, s.toFloat(), s * 0.58f)
        p.color = Color.rgb(194, 146, 48)
        c.drawRect(0f, s * 0.52f, s.toFloat(), s * 0.58f, p)
        p.color = Color.rgb(20, 22, 24)
        for (x in -32 until s + 48 step 24) {
            val path = android.graphics.Path()
            path.moveTo(x.toFloat(), s * 0.58f)
            path.lineTo(x + 12f, s * 0.58f)
            path.lineTo(x + 22f, s * 0.52f)
            path.lineTo(x + 10f, s * 0.52f)
            path.close()
            c.drawPath(path, p)
        }
        c.restore()

        // Concrete panel seams
        p.color = Color.argb(170, 12, 15, 17)
        p.strokeWidth = 3f
        c.drawLine(0f, s * 0.25f, s.toFloat(), s * 0.25f, p)
        c.drawLine(s * 0.5f, 0f, s * 0.5f, s.toFloat(), p)
        c.drawLine(2f, 0f, 2f, s.toFloat(), p)

        // Grime, chipping, rust drips
        for (i in 0 until 650) {
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            val r = 1f + rnd.nextFloat() * 4.5f
            val shade = rnd.nextInt(18, 80)
            p.color = Color.argb(rnd.nextInt(18, 55), shade, shade + 2, shade)
            c.drawCircle(x, y, r, p)
        }
        for (i in 0 until 26) {
            val x = rnd.nextFloat() * s
            val y0 = rnd.nextFloat() * s * 0.7f
            val len = 25f + rnd.nextFloat() * 75f
            p.shader = LinearGradient(x, y0, x, y0 + len, Color.argb(115, 92, 42, 18), Color.argb(0, 60, 28, 12), Shader.TileMode.CLAMP)
            c.drawRect(x, y0, x + 2f + rnd.nextFloat() * 5f, y0 + len, p)
        }
        p.shader = null
        // Bottom dampness
        p.shader = LinearGradient(0f, s * 0.78f, 0f, s.toFloat(), Color.argb(0, 8, 10, 12), Color.argb(165, 8, 10, 12), Shader.TileMode.CLAMP)
        c.drawRect(0f, s * 0.78f, s.toFloat(), s.toFloat(), p)
        return bmp
    }

    private fun createSteelWallBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(1302)

        c.drawColor(Color.rgb(44, 49, 53))
        // Corrugated vertical ribs
        for (x in 0 until s step 16) {
            p.shader = LinearGradient(
                x.toFloat(), 0f, (x + 16).toFloat(), 0f,
                intArrayOf(Color.rgb(28, 32, 36), Color.rgb(74, 80, 86), Color.rgb(52, 56, 60), Color.rgb(24, 27, 30)),
                floatArrayOf(0f, 0.35f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(x.toFloat(), 0f, (x + 16).toFloat(), s.toFloat(), p)
        }
        p.shader = null
        // Heavy cross beams with rivets
        for (y in listOf(0f, 120f, 236f)) {
            p.color = Color.rgb(34, 38, 42)
            c.drawRect(0f, y, s.toFloat(), y + 20f, p)
            p.color = Color.rgb(18, 20, 22)
            c.drawRect(0f, y + 17f, s.toFloat(), y + 20f, p)
            p.color = Color.rgb(92, 96, 100)
            for (rx in 12 until s step 24) {
                c.drawCircle(rx.toFloat(), y + 9f, 3.2f, p)
            }
        }
        // Rust patches
        for (i in 0 until 45) {
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            val r = 6f + rnd.nextFloat() * 22f
            p.shader = RadialGradient(x, y, r, Color.argb(120, 112, 48, 20), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p)
        }
        p.shader = null
        // Subtle diagonal hazard mark at bottom
        p.color = Color.argb(150, 168, 52, 38)
        c.drawRect(0f, s * 0.85f, s.toFloat(), s * 0.9f, p)
        return bmp
    }

    private fun createWetFloorBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(1303)

        c.drawColor(Color.rgb(52, 56, 58))
        // Concrete slab tiles
        p.color = Color.rgb(26, 29, 31)
        p.strokeWidth = 3f
        c.drawRect(2f, 2f, 126f, 126f, Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.rgb(22, 25, 28) })
        c.drawRect(130f, 2f, 254f, 126f, Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.rgb(22, 25, 28) })
        c.drawRect(2f, 130f, 126f, 254f, Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.rgb(22, 25, 28) })
        c.drawRect(130f, 130f, 254f, 254f, Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.rgb(22, 25, 28) })

        // Aggregate noise
        for (i in 0 until 900) {
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            val v = rnd.nextInt(32, 92)
            p.color = Color.argb(rnd.nextInt(25, 65), v, v + 2, v + 3)
            c.drawCircle(x, y, 0.8f + rnd.nextFloat() * 2.5f, p)
        }
        // Dark reflective oil/water puddles (shader reads dark luma as wet glossy specular!)
        for (i in 0 until 9) {
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            val r = 20f + rnd.nextFloat() * 44f
            p.shader = RadialGradient(x, y, r, Color.argb(190, 14, 18, 22), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p)
        }
        p.shader = null
        // Cracks
        p.color = Color.argb(150, 12, 13, 15)
        p.strokeWidth = 1.6f
        for (i in 0 until 8) {
            var x = rnd.nextFloat() * s
            var y = rnd.nextFloat() * s
            for (k in 0 until 5) {
                val nx = x + rnd.nextFloat() * 30f - 15f
                val ny = y + rnd.nextFloat() * 30f - 15f
                c.drawLine(x, y, nx, ny, p)
                x = nx; y = ny
            }
        }
        return bmp
    }

    private fun createCeilingBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(1304)

        c.drawColor(Color.rgb(28, 32, 36))
        // Ribbed concrete ceiling coffers
        p.color = Color.rgb(42, 47, 52)
        for (x in 0 until s step 64) {
            c.drawRect(x.toFloat(), 0f, x + 12f, s.toFloat(), p)
        }
        for (y in 0 until s step 64) {
            c.drawRect(0f, y.toFloat(), s.toFloat(), y + 10f, p)
        }
        // Dark conduit pipes running along ceiling
        p.color = Color.rgb(18, 22, 24)
        c.drawRect(0f, 92f, s.toFloat(), 106f, p)
        c.drawRect(0f, 154f, s.toFloat(), 164f, p)
        p.color = Color.rgb(68, 72, 75)
        c.drawRect(0f, 94f, s.toFloat(), 98f, p)
        for (i in 0 until 320) {
            p.color = Color.argb(30, rnd.nextInt(15, 65), rnd.nextInt(15, 65), rnd.nextInt(15, 65))
            c.drawCircle(rnd.nextFloat() * s, rnd.nextFloat() * s, 2f + rnd.nextFloat() * 4f, p)
        }
        return bmp
    }

    private fun createFurnaceBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(1305)

        c.drawColor(Color.rgb(36, 30, 28))
        // Heavy bolted armor plating
        for (y in 0 until s step 64) {
            p.color = Color.rgb(58, 42, 34)
            c.drawRect(6f, y + 6f, s - 6f, y + 58f, p)
            p.color = Color.rgb(22, 18, 16)
            c.drawRect(6f, y + 54f, s - 6f, y + 58f, p)
            for (rx in 18 until s step 32) {
                p.color = Color.rgb(94, 72, 60)
                c.drawCircle(rx.toFloat(), y + 14f, 3f, p)
                c.drawCircle(rx.toFloat(), y + 48f, 3f, p)
            }
        }
        // Glowing blast-furnace heat grate slits
        for (sy in listOf(92f, 108f, 124f, 140f)) {
            p.shader = LinearGradient(44f, sy, 212f, sy, intArrayOf(Color.rgb(160, 40, 10), Color.rgb(255, 170, 55), Color.rgb(160, 40, 10)), null, Shader.TileMode.CLAMP)
            c.drawRect(44f, sy, 212f, sy + 7f, p)
        }
        p.shader = null
        // Soot stains
        for (i in 0 until 80) {
            p.color = Color.argb(65, 12, 10, 10)
            c.drawCircle(rnd.nextFloat() * s, rnd.nextFloat() * s, 4f + rnd.nextFloat() * 14f, p)
        }
        return bmp
    }

    private fun createPillarBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(58, 62, 64))
        // Vertical corner chamfers
        p.color = Color.rgb(34, 38, 40)
        c.drawRect(0f, 0f, 22f, s.toFloat(), p)
        c.drawRect(s - 22f, 0f, s.toFloat(), s.toFloat(), p)
        // High-visibility industrial yellow-black warning chevrons at waist height
        c.save()
        c.clipRect(0f, s * 0.48f, s.toFloat(), s * 0.72f)
        p.color = Color.rgb(198, 152, 46)
        c.drawRect(0f, s * 0.48f, s.toFloat(), s * 0.72f, p)
        p.color = Color.rgb(20, 22, 24)
        for (x in -60 until s + 60 step 36) {
            val path = android.graphics.Path()
            path.moveTo(x.toFloat(), s * 0.72f)
            path.lineTo(x + 18f, s * 0.72f)
            path.lineTo(x + 48f, s * 0.48f)
            path.lineTo(x + 30f, s * 0.48f)
            path.close()
            c.drawPath(path, p)
        }
        c.restore()
        return bmp
    }

    private fun createFuseBoxBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(42, 52, 56))
        p.color = Color.rgb(24, 28, 30)
        c.drawRect(8f, 8f, s - 8f, s - 8f, p)
        p.color = Color.rgb(220, 172, 54)
        c.drawRect(14f, 14f, s - 14f, 44f, p)
        // Glowing amber lightning triangle
        val path = android.graphics.Path().apply {
            moveTo(64f, 52f); lineTo(92f, 100f); lineTo(36f, 100f); close()
        }
        p.color = Color.rgb(235, 190, 58)
        c.drawPath(path, p)
        p.color = Color.rgb(255, 120, 30)
        c.drawCircle(64f, 84f, 7f, p)
        return bmp
    }

    private fun createLockerBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(42, 56, 58))
        p.color = Color.rgb(22, 28, 30)
        c.drawRect(6f, 6f, s - 6f, s - 6f, p)
        p.color = Color.rgb(54, 72, 74)
        c.drawRect(10f, 10f, s - 10f, s - 10f, p)
        // Alien: Isolation vertical louver vents!
        p.color = Color.rgb(10, 12, 14)
        for (vy in 22..54 step 7) {
            c.drawRect(24f, vy.toFloat(), s - 24f, vy + 3.5f, p)
        }
        // Handle
        p.color = Color.rgb(176, 152, 92)
        c.drawRect(s - 28f, 68f, s - 20f, 88f, p)
        return bmp
    }

    private fun createExitGateBitmap(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(32, 36, 38))
        // Steel rolling shutter slats
        for (y in 0 until s step 16) {
            p.color = if ((y / 16) % 2 == 0) Color.rgb(54, 58, 62) else Color.rgb(38, 42, 46)
            c.drawRect(0f, y.toFloat(), s.toFloat(), y + 14f, p)
        }
        // Center seam
        p.color = Color.rgb(12, 14, 16)
        c.drawRect(s / 2f - 4f, 0f, s / 2f + 4f, s.toFloat(), p)
        // Hazard warning bar across middle
        c.save()
        c.clipRect(0f, s * 0.42f, s.toFloat(), s * 0.56f)
        p.color = Color.rgb(206, 152, 44)
        c.drawRect(0f, s * 0.42f, s.toFloat(), s * 0.56f, p)
        p.color = Color.rgb(18, 20, 22)
        for (x in -40 until s + 40 step 30) {
            val path = android.graphics.Path()
            path.moveTo(x.toFloat(), s * 0.56f)
            path.lineTo(x + 15f, s * 0.56f)
            path.lineTo(x + 35f, s * 0.42f)
            path.lineTo(x + 20f, s * 0.42f)
            path.close()
            c.drawPath(path, p)
        }
        c.restore()
        return bmp
    }

    private fun createSoftGlowBitmap(): Bitmap {
        val s = 64
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            s / 2f, s / 2f, s / 2f,
            intArrayOf(Color.argb(255, 255, 255, 255), Color.argb(120, 255, 255, 255), Color.argb(0, 255, 255, 255)),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(s / 2f, s / 2f, s / 2f, p)
        return bmp
    }
}
