package com.example.batterywidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.*
import android.widget.RemoteViews

// No click action is set, so pressing the widget does nothing.
class FocusWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.focus_widget)
        views.setImageViewBitmap(R.id.img, render())
        manager.updateAppWidget(ids, views)
    }

    private fun white(a: Int) = Color.argb(a, 255, 255, 255)

    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

    private fun stroke(w: Float) = paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = w
        strokeCap = Paint.Cap.ROUND
    }

    private fun render(): Bitmap {
        val bmp = Bitmap.createBitmap(720, 720, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(360f, 360f)
        c.scale(0.7f, 0.7f)
        c.translate(-553.5f, -269f)

        val pill = RectF(53f, 93f, 1054f, 445f)
        val shape = Path().apply { addRoundRect(pill, 176f, 176f, Path.Direction.CW) }

        // Almost clear center, so there's no gray
        c.drawPath(shape, paint().apply {
            shader = LinearGradient(0f, 93f, 0f, 445f,
                intArrayOf(white(40), white(4), white(28)), null, Shader.TileMode.CLAMP)
        })

        // Thick liquid edge and curved reflections
        c.save()
        c.clipPath(shape)
        c.drawPath(shape, stroke(46f).apply {
            alpha = 90
            maskFilter = BlurMaskFilter(20f, BlurMaskFilter.Blur.NORMAL)
        })
        val shine = stroke(18f).apply {
            alpha = 190
            maskFilter = BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawArc(RectF(75f, 115f, 383f, 423f), 165f, 90f, false, shine)
        c.drawArc(RectF(724f, 115f, 1032f, 423f), -15f, 90f, false, shine)
        c.drawLine(300f, 114f, 720f, 114f, shine.apply { alpha = 80; strokeWidth = 9f })
        c.restore()

        // Bright rim
        c.drawPath(shape, stroke(5f).apply {
            shader = LinearGradient(53f, 93f, 1054f, 445f,
                intArrayOf(white(255), white(70), white(110), white(255)),
                floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP)
        })

        // Chain icon
        val cx = 294.5f
        val cy = 268.5f
        val a = RectF(cx - 23.5f, cy - 26.5f, cx + 79.5f, cy + 26.5f)
        val b = RectF(cx - 79.5f, cy - 26.5f, cx + 23.5f, cy + 26.5f)
        val line = stroke(17f)
        val cut = stroke(31f).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        c.saveLayer(null, null)
        c.rotate(-45f, cx, cy)
        c.drawRoundRect(a, 26.5f, 26.5f, line)
        c.drawRoundRect(b, 26.5f, 26.5f, line)
        for ((ring, top) in listOf(a to true, b to false)) {
            c.save()
            c.clipRect(cx - 100f, if (top) cy - 60f else cy, cx + 100f, if (top) cy else cy + 60f)
            c.drawRoundRect(ring, 26.5f, 26.5f, cut)
            c.drawRoundRect(ring, 26.5f, 26.5f, line)
            c.restore()
        }
        c.restore()

        // Label
        val text = paint().apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = 160f
            setShadowLayer(8f, 0f, 2f, Color.argb(70, 0, 0, 0))
        }
        text.textScaleX = 428f / text.measureText("Focus")
        c.drawText("Focus", 442f, 327f, text)

        return bmp
    }
}
