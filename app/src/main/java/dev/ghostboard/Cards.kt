package dev.ghostboard

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File

/** A message as a picture: your text, centred on a gradient. Shared as an image, never saved outside the app's cache. */
object Cards {
    class Style(val name: String, val colors: IntArray, val ink: Int)

    val STYLES = listOf(
        Style("Aurora", intArrayOf(0xFF0B1F3A.toInt(), 0xFF1E6F6A.toInt(), 0xFF7BE0AD.toInt()), 0xFFFFFFFF.toInt()),
        Style("Sunset", intArrayOf(0xFF3A1C71.toInt(), 0xFFD76D77.toInt(), 0xFFFFAF7B.toInt()), 0xFFFFFFFF.toInt()),
        Style("Ocean", intArrayOf(0xFF023E8A.toInt(), 0xFF0096C7.toInt(), 0xFF90E0EF.toInt()), 0xFFFFFFFF.toInt()),
        Style("Neon", intArrayOf(0xFF1A0033.toInt(), 0xFF7B2FF7.toInt(), 0xFFF107A3.toInt()), 0xFFFFFFFF.toInt()),
        Style("Paper", intArrayOf(0xFFFAF6EE.toInt(), 0xFFF1E9D8.toInt()), 0xFF2A2620.toInt()),
        Style("Night", intArrayOf(0xFF111318.toInt(), 0xFF1D2230.toInt()), 0xFFF2F3F7.toInt()),
    )

    const val AUTHORITY = "dev.ghostboard.cards"
    private const val SIZE = 1080
    private const val PAD = 120

    fun render(text: String, style: Style): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), style.colors, null, Shader.TileMode.CLAMP)
        })
        val quote = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (style.ink and 0xFFFFFF) or 0x30000000; textSize = 420f; typeface = android.graphics.Typeface.SERIF }
        cv.drawText("“", 60f, 360f, quote)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = style.ink; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) }
        val w = SIZE - 2 * PAD
        val box = SIZE - 2 * PAD - 80
        var size = 84f
        fun layout() = StaticLayout.Builder.obtain(text, 0, text.length, paint.also { it.textSize = size }, w)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.15f).build()
        var l = layout()
        while (l.height > box && size > 28f) { size -= 4f; l = layout() }  // ponytail: a very long text is cut off at the bottom
        cv.save(); cv.translate(PAD.toFloat(), (SIZE - l.height) / 2f + 20f); l.draw(cv); cv.restore()
        return bmp
    }

    private fun dir(ctx: Context) = File(ctx.cacheDir, "cards").apply { mkdirs() }

    /** Writes the card as a PNG and returns its content address. Older cards are deleted. */
    fun save(ctx: Context, bmp: Bitmap): Uri {
        val d = dir(ctx); d.listFiles()?.forEach { it.delete() }
        val name = "card-${System.currentTimeMillis()}.png"
        File(d, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(name).build()
    }
}

/** Hands a card to the app you share it with. Not exported: it only opens addresses Ghostboard granted. */
class CardProvider : ContentProvider() {
    override fun onCreate() = true
    private fun file(uri: Uri) = File(File(context!!.cacheDir, "cards"), uri.lastPathSegment.orEmpty().substringAfterLast('/'))
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f = file(uri)
        if (!f.isFile) throw java.io.FileNotFoundException()
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun getType(uri: Uri) = "image/png"
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor =
        MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply { addRow(arrayOf("ghostboard-card.png", file(uri).length())) }
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
