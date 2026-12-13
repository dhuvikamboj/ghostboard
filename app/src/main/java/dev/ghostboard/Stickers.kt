package dev.ghostboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/** Sticker poses: an Open Peeps face, a caption, a colour and a few drawn extras. Made fresh from your avatar. */
object Stickers {
    enum class Extra { NONE, HEARTS, SPARKLES, SWEAT, ZZZ, ANGER, TEAR, BLUSH, NOTES }

    class Pose(val id: String, val face: String, val caption: String, val bg: Int, val extra: Extra = Extra.NONE, val couple: Boolean = false)

    private fun c(h: Long) = (0xFF000000 or h).toInt()

    val POSES = listOf(
        Pose("hi", "smile", "hi!", c(0xFFD166)),
        Pose("yay", "smileBig", "yay!", c(0xFF9F1C), Extra.SPARKLES),
        Pose("lol", "smileLOL", "LOL", c(0xFFE066)),
        Pose("love", "lovingGrin1", "love it", c(0xFF8FA3), Extra.HEARTS),
        Pose("kiss", "lovingGrin2", "mwah", c(0xFFB3C1), Extra.HEARTS),
        Pose("aww", "cute", "aww", c(0xFFC8DD), Extra.BLUSH),
        Pose("yum", "eatingHappy", "yum", c(0xFFB562)),
        Pose("tease", "cheeky", "teehee", c(0xCDB4DB)),
        Pose("wow", "awe", "wow", c(0xA2D2FF), Extra.SPARKLES),
        Pose("yikes", "fear", "yikes", c(0xB8E0D2), Extra.SWEAT),
        Pose("ohno", "concernedFear", "oh no", c(0xBDE0FE), Extra.SWEAT),
        Pose("sleepy", "tired", "sleepy", c(0xA9B4C2), Extra.ZZZ),
        Pose("grr", "rage", "grr", c(0xFF6B6B), Extra.ANGER),
        Pose("mad", "veryAngry", "mad", c(0xE5383B), Extra.ANGER),
        Pose("chill", "calm", "chill", c(0x95D5B2)),
        Pose("ok", "serious", "ok.", c(0xCED4DA)),
        Pose("hmm", "suspicious", "hmm", c(0xE9C46A)),
        Pose("meh", "contempt", "meh", c(0xADB5BD)),
        Pose("sorry", "solemn", "sorry", c(0xBBD0FF), Extra.TEAR),
        Pose("omg", "hectic", "omg", c(0xFFADAD)),
        Pose("go", "driven", "let's go", c(0x80ED99)),
        Pose("peace", "eyesClosed", "peace", c(0xCAFFBF)),
        Pose("heh", "smileTeethGap", "heh", c(0xFDFFB6)),
        Pose("music", "smile", "vibing", c(0x9BF6FF), Extra.NOTES),
        // Two of you. Needs a partner avatar.
        Pose("us", "smileBig", "us", c(0xFFC8DD), Extra.HEARTS, couple = true),
        Pose("missyou", "solemn", "miss you", c(0xBDE0FE), Extra.HEARTS, couple = true),
        Pose("mine", "cute", "mine", c(0xFFAFCC), Extra.BLUSH, couple = true),
        Pose("together", "lovingGrin1", "together", c(0xFFB3C1), Extra.HEARTS, couple = true),
        Pose("fight", "rage", "hmph", c(0xFFADAD), Extra.ANGER, couple = true),
        Pose("sleep2", "tired", "nite nite", c(0xA9B4C2), Extra.ZZZ, couple = true),
    )

    private const val S = 512
    private val fill by lazy { Paint(Paint.ANTI_ALIAS_FLAG) }  // lazy: the poses can be read where Android's Paint isn't (tests)
    private val text by lazy { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-black", Typeface.NORMAL) } }

    fun render(ctx: Context, me: Avatar, partner: Avatar?, pose: Pose): Bitmap {
        val bmp = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        fill.style = Paint.Style.FILL; fill.color = pose.bg
        cv.drawCircle(S / 2f, S / 2f, 246f, fill)
        cv.save()
        cv.clipPath(Path().apply { addCircle(S / 2f, S / 2f, 246f, Path.Direction.CW) })
        val two = pose.couple && partner != null
        if (two) {
            val s = 0.46f
            cv.save(); cv.translate(-60f, 56f); cv.scale(s, s); Peeps.draw(cv, ctx, me, Peeps.faceIndex(ctx, pose.face)); cv.restore()
            cv.save(); cv.translate(210f, 56f); cv.scale(s, s); Peeps.draw(cv, ctx, partner!!, Peeps.faceIndex(ctx, pose.face)); cv.restore()
        } else {
            val s = 0.74f
            cv.save(); cv.translate((S - Peeps.SIZE * s) / 2f, 18f); cv.scale(s, s); Peeps.draw(cv, ctx, me, Peeps.faceIndex(ctx, pose.face)); cv.restore()
        }
        cv.restore()
        extras(cv, pose.extra)
        caption(cv, pose.caption)
        return bmp
    }

    private fun caption(cv: Canvas, t: String) {
        text.textSize = if (t.length > 6) 56f else 72f
        text.style = Paint.Style.STROKE; text.strokeWidth = 14f; text.strokeJoin = Paint.Join.ROUND; text.color = 0xFFFFFFFF.toInt()
        cv.drawText(t, S / 2f, 468f, text)
        text.style = Paint.Style.FILL; text.color = 0xFF1B1B2F.toInt()
        cv.drawText(t, S / 2f, 468f, text)
    }

    private fun heart(cv: Canvas, x: Float, y: Float, s: Float, color: Int) {
        val p = Path().apply {
            moveTo(x, y + 0.9f * s)
            cubicTo(x - 1.6f * s, y - 0.1f * s, x - 0.9f * s, y - 1.1f * s, x, y - 0.35f * s)
            cubicTo(x + 0.9f * s, y - 1.1f * s, x + 1.6f * s, y - 0.1f * s, x, y + 0.9f * s)
        }
        fill.color = color; cv.drawPath(p, fill)
    }

    private fun sparkle(cv: Canvas, x: Float, y: Float, r: Float) {
        val p = Path().apply {
            moveTo(x, y - r); quadTo(x, y, x + r, y); quadTo(x, y, x, y + r); quadTo(x, y, x - r, y); quadTo(x, y, x, y - r)
        }
        fill.color = 0xFFFFFFFF.toInt(); cv.drawPath(p, fill)
    }

    private fun drop(cv: Canvas, x: Float, y: Float, r: Float, color: Int) {
        val p = Path().apply { moveTo(x, y - r * 1.6f); cubicTo(x + r * 1.3f, y - r * 0.2f, x + r, y + r, x, y + r); cubicTo(x - r, y + r, x - r * 1.3f, y - r * 0.2f, x, y - r * 1.6f) }
        fill.color = color; cv.drawPath(p, fill)
    }

    private fun extras(cv: Canvas, e: Extra) {
        fill.style = Paint.Style.FILL
        when (e) {
            Extra.NONE -> {}
            Extra.HEARTS -> { heart(cv, 410f, 110f, 26f, 0xFFE5383B.toInt()); heart(cv, 450f, 175f, 16f, 0xFFFF6B81.toInt()); heart(cv, 90f, 130f, 20f, 0xFFFF6B81.toInt()) }
            Extra.SPARKLES -> { sparkle(cv, 410f, 100f, 34f); sparkle(cv, 100f, 150f, 24f); sparkle(cv, 455f, 200f, 16f) }
            Extra.SWEAT -> drop(cv, 400f, 130f, 20f, 0xFF4CC9F0.toInt())
            Extra.TEAR -> { drop(cv, 330f, 300f, 14f, 0xFF4CC9F0.toInt()); drop(cv, 200f, 300f, 14f, 0xFF4CC9F0.toInt()) }
            Extra.BLUSH -> { fill.color = 0x66FF6B81; cv.drawOval(150f, 270f, 215f, 305f, fill); cv.drawOval(290f, 270f, 355f, 305f, fill) }
            Extra.ZZZ -> {
                text.style = Paint.Style.FILL; text.color = 0xFF1B1B2F.toInt()
                text.textSize = 70f; cv.drawText("Z", 410f, 120f, text); text.textSize = 48f; cv.drawText("z", 450f, 80f, text); text.textSize = 32f; cv.drawText("z", 478f, 50f, text)
            }
            Extra.ANGER -> {
                fill.color = 0xFFE5383B.toInt()
                for (a in listOf(0f to 0f)) { cv.drawRoundRect(392f, 70f, 452f, 86f, 8f, 8f, fill); cv.drawRoundRect(414f, 48f, 430f, 108f, 8f, 8f, fill) }
            }
            Extra.NOTES -> {
                text.style = Paint.Style.FILL; text.color = 0xFF1B1B2F.toInt(); text.textSize = 70f
                cv.drawText("♪", 410f, 110f, text); text.textSize = 48f; cv.drawText("♫", 100f, 150f, text)
            }
        }
    }
}
