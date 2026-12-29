package com.manifest.app.system

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.manifest.app.data.ImageStore
import com.manifest.app.data.VisionBoard
import com.manifest.app.data.VisionBoardElement
import com.manifest.app.domain.Catalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.max

/** Font size of board text as a fraction of board width; shared by the editor and the exporter. */
const val BOARD_TEXT_SIZE = 0.065f

class BoardExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val images: ImageStore,
) {
    private val width = 2160
    private val height = 3840

    private fun render(board: VisionBoard, elements: List<VisionBoardElement>): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val (top, bottom) = Catalog.boardBackgrounds[board.background.coerceIn(Catalog.boardBackgrounds.indices)]
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), top.toInt(), bottom.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        if (board.backgroundImage.isNotEmpty()) {
            BitmapFactory.decodeFile(images.file(board.backgroundImage).path)?.let { bg ->
                val s = max(width.toFloat() / bg.width, height.toFloat() / bg.height)
                val w = bg.width * s
                val h = bg.height * s
                canvas.drawBitmap(bg, null, RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2), paint)
                bg.recycle()
            }
        }

        elements.sortedBy { it.z }.forEach { e ->
            canvas.save()
            canvas.translate(e.x * width, e.y * height)
            canvas.rotate(e.rotation)
            canvas.scale(e.scale, e.scale)
            val w = e.width * width
            if (e.type == "IMAGE") {
                BitmapFactory.decodeFile(images.file(e.content).path)?.let { image ->
                    val h = w / e.aspect
                    canvas.drawBitmap(image, null, RectF(-w / 2, -h / 2, w / 2, h / 2), paint)
                    image.recycle()
                }
            } else {
                val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Catalog.textColors[e.color.coerceIn(Catalog.textColors.indices)].toInt()
                    textSize = BOARD_TEXT_SIZE * width
                    typeface = Typeface.SERIF
                }
                val layout = StaticLayout.Builder.obtain(e.content, 0, e.content.length, text, w.toInt())
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
                canvas.translate(-w / 2, -layout.height / 2f)
                layout.draw(canvas)
            }
            canvas.restore()
        }
        return bitmap
    }

    /** Saves a 2160x3840 PNG to Pictures/MANIFEST. */
    suspend fun toGallery(board: VisionBoard, elements: List<VisionBoardElement>): Uri? = withContext(Dispatchers.IO) {
        val bitmap = render(board, elements)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "manifest-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MANIFEST")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        uri?.let { target ->
            context.contentResolver.openOutputStream(target)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        bitmap.recycle()
        uri
    }

    /** Renders into private storage for use as the app background. Returns the file name. */
    suspend fun toBackground(board: VisionBoard, elements: List<VisionBoardElement>): String = withContext(Dispatchers.IO) {
        val bitmap = render(board, elements)
        val name = "background-${System.currentTimeMillis()}.png"
        images.dir.listFiles()?.filter { it.name.startsWith("background-") }?.forEach { it.delete() }
        images.file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        name
    }
}
