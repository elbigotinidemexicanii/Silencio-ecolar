package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

/**
 * Generates crisp procedural textures (tiles, terrazzo, plaster wainscoting, lockers,
 * green chalkboard with Spanish notes, bookshelves, doors, grass, ceiling, key glow)
 * and uploads them to OpenGL ES 2.0 mipmapped textures.
 */
object ProceduralTextures {

    fun createAllGlTextures(): IntArray {
        val bitmaps = listOf(
            makeBathTile(),
            makeTerrazzo(),
            makePlasterWall(),
            makeBathWall(),
            makeWood(),
            makeLocker(),
            makeChalkboard(),
            makeGrass(),
            makeCeiling(),
            makeBookshelf(),
            makeDoor(),
            makeKeyGlow()
        )
        val ids = IntArray(bitmaps.size)
        GLES20.glGenTextures(ids.size, ids, 0)
        for (i in bitmaps.indices) {
            val bmp = bitmaps[i]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[i])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            bmp.recycle()
        }
        return ids
    }

    private fun makeBathTile(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(10)
        c.drawColor(Color.rgb(66, 82, 78))
        val p = Paint()
        val cell = 64
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                val shade = rng.nextInt(-10, 14)
                val even = (x + y) % 2 == 0
                p.color = if (even) Color.rgb(112 + shade, 134 + shade, 128 + shade)
                else Color.rgb(86 + shade, 108 + shade, 102 + shade)
                c.drawRect((x * cell + 3).toFloat(), (y * cell + 3).toFloat(), ((x + 1) * cell - 2).toFloat(), ((y + 1) * cell - 2).toFloat(), p)
            }
        }
        // Subtle grime speckles
        for (i in 0..300) {
            p.color = Color.argb(rng.nextInt(18, 45), 35, 42, 36)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, rng.nextFloat() * 3.5f, p)
        }
        return bmp
    }

    private fun makeTerrazzo(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(22)
        c.drawColor(Color.rgb(92, 98, 104))
        val p = Paint()
        // Subtle tile grid
        p.color = Color.argb(70, 38, 44, 52)
        p.strokeWidth = 3f
        c.drawLine(0f, 128f, 256f, 128f, p)
        c.drawLine(128f, 0f, 128f, 256f, p)
        // Terrazzo chips
        for (i in 0..550) {
            val pick = rng.nextInt(3)
            p.color = when (pick) {
                0 -> Color.argb(130, 152, 148, 138)
                1 -> Color.argb(120, 62, 68, 76)
                else -> Color.argb(95, 118, 102, 90)
            }
            val cx = rng.nextFloat() * size
            val cy = rng.nextFloat() * size
            val r = rng.nextFloat() * 3.2f + 0.8f
            c.drawRect(cx, cy, cx + r, cy + r, p)
        }
        return bmp
    }

    private fun makePlasterWall(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Upper aged cream plaster + lower sage wainscoting
        p.shader = LinearGradient(0f, 0f, 0f, 160f, Color.rgb(160, 156, 142), Color.rgb(128, 126, 114), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 256f, 160f, p)
        p.shader = null
        // Trim strip
        p.color = Color.rgb(74, 62, 50)
        c.drawRect(0f, 156f, 256f, 168f, p)
        // Lower wainscoting
        p.shader = LinearGradient(0f, 168f, 0f, 256f, Color.rgb(76, 98, 96), Color.rgb(48, 64, 64), Shader.TileMode.CLAMP)
        c.drawRect(0f, 168f, 256f, 256f, p)
        p.shader = null
        val rng = Random(33)
        for (i in 0..280) {
            p.color = Color.argb(rng.nextInt(10, 28), 30, 28, 22)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, rng.nextFloat() * 6f, p)
        }
        return bmp
    }

    private fun makeBathWall(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 114, 110))
        val p = Paint()
        val rng = Random(44)
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val s = rng.nextInt(-8, 10)
                p.color = Color.rgb(112 + s, 140 + s, 134 + s)
                c.drawRect((x * 32 + 2).toFloat(), (y * 32 + 2).toFloat(), ((x + 1) * 32 - 2).toFloat(), ((y + 1) * 32 - 2).toFloat(), p)
            }
        }
        // Water stain streaks
        for (i in 0..16) {
            p.color = Color.argb(38, 42, 54, 48)
            val sx = rng.nextFloat() * size
            c.drawRect(sx, 0f, sx + rng.nextFloat() * 6f + 2f, rng.nextFloat() * 190f, p)
        }
        return bmp
    }

    private fun makeWood(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(118, 82, 52))
        val p = Paint()
        val rng = Random(55)
        for (y in 0 until size step 3) {
            val s = rng.nextInt(-18, 18)
            p.color = Color.rgb((118 + s).coerceIn(40, 200), (82 + s / 2).coerceIn(30, 170), (50 + s / 3).coerceIn(20, 130))
            c.drawRect(0f, y.toFloat(), size.toFloat(), (y + 3).toFloat(), p)
        }
        p.color = Color.argb(60, 48, 30, 18)
        c.drawRect(0f, 126f, 256f, 130f, p)
        return bmp
    }

    private fun makeLocker(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(58, 92, 128))
        val p = Paint()
        for (i in 0 until 4) {
            val lx = i * 64f
            p.color = Color.rgb(42, 68, 98)
            c.drawRect(lx, 0f, lx + 4f, 256f, p)
            // Vents
            p.color = Color.rgb(24, 38, 56)
            for (v in 0 until 5) {
                c.drawRect(lx + 14f, 26f + v * 12f, lx + 50f, 32f + v * 12f, p)
            }
            // Handle
            p.color = Color.rgb(185, 192, 198)
            c.drawRect(lx + 48f, 118f, lx + 54f, 148f, p)
            // Number badge
            p.color = Color.rgb(212, 198, 142)
            c.drawRect(lx + 24f, 12f, lx + 40f, 20f, p)
        }
        return bmp
    }

    private fun makeChalkboard(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(32, 64, 48))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Wooden frame
        p.color = Color.rgb(112, 74, 42)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 14f
        c.drawRect(0f, 0f, 256f, 256f, p)
        // Chalk writing
        p.style = Paint.Style.FILL
        p.color = Color.argb(215, 232, 238, 228)
        p.textSize = 26f
        c.drawText("NO GRITES", 28f, 74f, p)
        p.textSize = 20f
        p.color = Color.argb(190, 225, 196, 178)
        c.drawText("LLAVE: DIRECCIÓN", 26f, 124f, p)
        p.color = Color.argb(175, 210, 220, 212)
        c.drawText("SALIDA: 18:00", 28f, 168f, p)
        c.drawText("CARRIE 14:30", 28f, 208f, p)
        return bmp
    }

    private fun makeGrass(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(46, 78, 44))
        val p = Paint()
        val rng = Random(77)
        for (i in 0..900) {
            val g = rng.nextInt(58, 118)
            p.color = Color.rgb(rng.nextInt(32, 64), g, rng.nextInt(28, 56))
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 4f, y + rng.nextFloat() * 10f + 4f, p)
        }
        return bmp
    }

    private fun makeCeiling(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(122, 126, 124))
        val p = Paint()
        p.color = Color.rgb(82, 86, 84)
        p.strokeWidth = 6f
        for (i in 0..4) {
            c.drawLine(0f, i * 64f, 256f, i * 64f, p)
            c.drawLine(i * 64f, 0f, i * 64f, 256f, p)
        }
        val rng = Random(88)
        for (i in 0..400) {
            p.color = Color.argb(38, 50, 52, 48)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 1.5f, p)
        }
        return bmp
    }

    private fun makeBookshelf(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(74, 48, 28))
        val p = Paint()
        val rng = Random(99)
        val bookColors = intArrayOf(
            Color.rgb(138, 48, 46),
            Color.rgb(42, 74, 118),
            Color.rgb(52, 98, 66),
            Color.rgb(168, 134, 62),
            Color.rgb(92, 58, 102)
        )
        for (shelf in 0 until 4) {
            val yBot = (shelf + 1) * 64f - 8f
            p.color = Color.rgb(48, 30, 16)
            c.drawRect(0f, yBot, 256f, yBot + 8f, p)
            var x = 6f
            while (x < 246f) {
                val bw = rng.nextInt(12, 22).toFloat()
                val bh = rng.nextInt(34, 52).toFloat()
                p.color = bookColors[rng.nextInt(bookColors.size)]
                c.drawRect(x, yBot - bh, (x + bw - 2f).coerceAtMost(250f), yBot, p)
                x += bw
            }
        }
        return bmp
    }

    private fun makeDoor(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(88, 62, 42))
        val p = Paint()
        p.color = Color.rgb(60, 42, 28)
        c.drawRect(24f, 24f, 232f, 118f, p)
        c.drawRect(24f, 138f, 232f, 232f, p)
        p.color = Color.rgb(110, 82, 56)
        c.drawRect(32f, 32f, 224f, 110f, p)
        c.drawRect(32f, 146f, 224f, 224f, p)
        // Brass knob
        p.color = Color.rgb(218, 178, 86)
        c.drawCircle(206f, 134f, 12f, p)
        return bmp
    }

    private fun makeKeyGlow(): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(245, 228, 170))
        return bmp
    }
}
