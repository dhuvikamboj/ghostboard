package dev.ghostboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/**
 * Your cartoon self: which head, face, beard, glasses and mask, and three colours. Kept as a short string in the
 * settings. The parts are the Open Peeps set by Pablo Stanley (CC0 1.0), see [Peeps].
 */
class Avatar(
    var head: Int = 0, var face: Int = 0, var beard: Int = -1, var glasses: Int = -1, var mask: Int = -1,
    var skin: Int = 0, var hair: Int = 0, var cloth: Int = 0,
) {
    fun encode() = listOf(head, face, beard, glasses, mask, skin, hair, cloth).joinToString(",")
    fun copy() = decode(encode())!!

    companion object {
        // Counts of the parts in assets/peeps.txt (a test checks they match).
        const val HEADS = 48; const val FACES = 30; const val BEARDS = 16; const val GLASSES = 8; const val MASKS = 2
        val SKIN = intArrayOf(0xFFFFDBB4.toInt(), 0xFFEDB98A.toInt(), 0xFFD08B5B.toInt(), 0xFFAE5D29.toInt(), 0xFF694D3D.toInt())
        val HAIR = intArrayOf(0xFF2C1B18.toInt(), 0xFFE8E1E1.toInt(), 0xFFECDCBF.toInt(), 0xFFD6B370.toInt(), 0xFFF59797.toInt(),
            0xFFB58143.toInt(), 0xFFA55728.toInt(), 0xFF724133.toInt(), 0xFF4A312C.toInt(), 0xFFC93305.toInt())
        val CLOTH = intArrayOf(0xFFE78276.toInt(), 0xFFFFCF77.toInt(), 0xFFFDEA6B.toInt(), 0xFF78E185.toInt(), 0xFF9DDADB.toInt(),
            0xFF8FA7DF.toInt(), 0xFFE279C7.toInt())

        fun decode(s: String?): Avatar? {
            val v = s?.split(',')?.mapNotNull { it.trim().toIntOrNull() } ?: return null
            if (v.size != 8) return null
            return Avatar(v[0].coerceIn(0, HEADS - 1), v[1].coerceIn(0, FACES - 1), v[2].coerceIn(-1, BEARDS - 1),
                v[3].coerceIn(-1, GLASSES - 1), v[4].coerceIn(-1, MASKS - 1),
                v[5].coerceIn(0, SKIN.size - 1), v[6].coerceIn(0, HAIR.size - 1), v[7].coerceIn(0, CLOTH.size - 1))
        }

        /** A random avatar: usually no mask, and about a third each with a beard or glasses. */
        fun random(r: java.util.Random = java.util.Random()) = Avatar(
            r.nextInt(HEADS), r.nextInt(FACES), if (r.nextInt(3) == 0) r.nextInt(BEARDS) else -1,
            if (r.nextInt(3) == 0) r.nextInt(GLASSES) else -1, -1, r.nextInt(SKIN.size), r.nextInt(HAIR.size), r.nextInt(CLOTH.size))
    }
}

/**
 * Draws the Open Peeps parts. They were converted once, at build time, to assets/peeps.txt by tools/peeps_convert.py:
 * every part is already placed on a 704 x 704 canvas, so drawing is just filling paths.
 */
object Peeps {
    const val SIZE = 704f

    private class Rec(val fill: String, val evenOdd: Boolean, val stroke: String?, val width: Float, val path: Path)
    private class Part(val name: String, val recs: List<Rec>)

    @Volatile private var parts: Map<String, List<Part>>? = null

    private fun load(ctx: Context): Map<String, List<Part>> = parts ?: synchronized(this) {
        parts ?: run {
            val out = LinkedHashMap<String, MutableList<Part>>()
            var recs: MutableList<Rec>? = null
            ctx.applicationContext.assets.open("peeps.txt").bufferedReader().useLines { lines ->
                for (l in lines) {
                    if (l.startsWith("part ")) {
                        val (_, kind, name) = l.split(' ', limit = 3)
                        recs = ArrayList(); out.getOrPut(kind) { ArrayList() }.add(Part(name, recs!!))
                    } else if (l.startsWith("p ")) {
                        val f = l.split(' ', limit = 6)
                        recs!!.add(Rec(f[1], f[2] == "e", f[3].takeIf { it != "-" }, f[4].toFloat(), path(f[5])))
                    }
                }
            }
            out.also { parts = it }
        }
    }

    /** M/L/C/Z with absolute numbers, space separated. */
    private fun path(d: String): Path {
        val p = Path(); val t = d.split(' '); var i = 0
        fun n() = t[i++].toFloat()
        while (i < t.size) when (t[i++]) {
            "M" -> p.moveTo(n(), n())
            "L" -> p.lineTo(n(), n())
            "C" -> p.cubicTo(n(), n(), n(), n(), n(), n())
            "Z" -> p.close()
        }
        return p
    }

    fun names(ctx: Context, kind: String): List<String> = load(ctx)[kind].orEmpty().map { it.name }
    fun faceIndex(ctx: Context, name: String) = names(ctx, "face").indexOf(name).coerceAtLeast(0)

    private fun color(spec: String, a: Avatar): Int = when (spec) {
        "@skin" -> Avatar.SKIN[a.skin]; "@hair" -> Avatar.HAIR[a.hair]; "@clothing" -> Avatar.CLOTH[a.cloth]
        else -> spec.removePrefix("#").let { h -> (if (h.length == 3) h.map { "$it$it" }.joinToString("") else h).toLong(16).toInt() or 0xFF000000.toInt() }
    }

    // A Paint per call: the editor draws thumbnails on one thread while the main thread draws the preview.
    private fun part(canvas: Canvas, ctx: Context, kind: String, index: Int, a: Avatar) {
        val p = load(ctx)[kind]?.getOrNull(index) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (r in p.recs) {
            r.path.fillType = if (r.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
            if (r.fill != "-") { paint.style = Paint.Style.FILL; paint.color = color(r.fill, a); canvas.drawPath(r.path, paint) }
            if (r.stroke != null) { paint.style = Paint.Style.STROKE; paint.strokeWidth = r.width; paint.color = color(r.stroke, a); canvas.drawPath(r.path, paint) }
        }
    }

    /** Draws [a] on the 704-unit canvas at the current transform. [face] overrides the avatar's own face (for poses). */
    fun draw(canvas: Canvas, ctx: Context, a: Avatar, face: Int = a.face) {
        part(canvas, ctx, "body", 0, a)
        part(canvas, ctx, "head", a.head, a)
        part(canvas, ctx, "face", face, a)
        if (a.beard >= 0) part(canvas, ctx, "beard", a.beard, a)
        if (a.mask >= 0) part(canvas, ctx, "mask", a.mask, a)
        if (a.glasses >= 0) part(canvas, ctx, "accessories", a.glasses, a)
    }
}
