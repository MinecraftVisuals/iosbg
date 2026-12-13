package com.example.batterywidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.BatteryManager
import android.widget.RemoteViews
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

// ---- Things you can change ----
private const val DEVICE_NAME = "iPhone"   // the label under the percentage
private const val TRACK_ALPHA = 0          // 0 = no faint track. Try 50 to show a faint track behind the bar/ring

// ---- Layout copied pixel-for-pixel from your 702 x 145 image ----
private const val W = 702
private const val H = 145

class BatteryWidget : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        schedule(context)
    }

    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        schedule(context)
        refresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY -> refresh(context)
        }
    }

    companion object {
        private const val WORK_NAME = "battery_refresh"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, BatteryWidget::class.java))
            if (ids.isEmpty()) return

            val bitmap = render(context, batteryPercent(context))

            // Tap the widget to refresh it
            val tapIntent = Intent(context, BatteryWidget::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            val tap = PendingIntent.getBroadcast(
                context, 0, tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            views.setImageViewBitmap(R.id.img, bitmap)
            views.setOnClickPendingIntent(R.id.img, tap)
            manager.updateAppWidget(ids, views)
        }

        private fun batteryPercent(context: Context): Int {
            val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            return if (level < 0 || scale <= 0) 0 else (level * 100 / scale).coerceIn(0, 100)
        }

        private fun render(context: Context, pct: Int): Bitmap {
            val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)

            // ---- Progress bar (x 13..311, y 103..119) ----
            val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val left = 13f
            val right = 311f
            val top = 103f
            val bottom = 119f
            if (TRACK_ALPHA > 0) {
                bar.alpha = TRACK_ALPHA
                c.drawRoundRect(RectF(left, top, right, bottom), 8f, 8f, bar)
                bar.alpha = 255
            }
            if (pct > 0) {
                val fillRight = left + (right - left) * pct / 100f
                c.drawRoundRect(RectF(left, top, maxOf(fillRight, left + 16f), bottom), 8f, 8f, bar)
            }

            // ---- Ring (center 614, 65.5 / radius 52.5 / thickness 11) ----
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 11f
                strokeCap = Paint.Cap.ROUND
                color = Color.WHITE
            }
            val oval = RectF(614f - 52.5f, 65.5f - 52.5f, 614f + 52.5f, 65.5f + 52.5f)
            if (TRACK_ALPHA > 0) {
                ring.alpha = TRACK_ALPHA
                c.drawArc(oval, 0f, 360f, false, ring)
                ring.alpha = 255
            }
            if (pct > 0) c.drawArc(oval, -90f, 360f * pct / 100f, false, ring)

            // ---- Icons (your PNGs in res/drawable-nodpi) ----
            val opts = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeResource(context.resources, R.drawable.phone_small, opts)
                ?.let { c.drawBitmap(it, 18f, 8f, null) }
            BitmapFactory.decodeResource(context.resources, R.drawable.phone_ring, opts)
                ?.let { c.drawBitmap(it, 596f, 38f, null) }

            // ---- Text (sized so "90%" is 76px wide and "iPhone" is 103px wide, like your image) ----
            drawFitted(c, "$pct%", "90%", 66f, 41f, 76f,
                Typeface.create("sans-serif-medium", Typeface.BOLD))
            drawFitted(c, DEVICE_NAME, "iPhone", 14f, 81f, 103f,
                Typeface.create("sans-serif-medium", Typeface.NORMAL))

            return bmp
        }

        private fun drawFitted(
            c: Canvas, text: String, refText: String,
            x: Float, baseline: Float, refWidth: Float, face: Typeface
        ) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = face
                textSize = 100f
            }
            p.textSize = 100f * refWidth / p.measureText(refText)
            c.drawText(text, x, baseline, p)
        }
    }
}

class RefreshWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        BatteryWidget.refresh(applicationContext)
        return Result.success()
    }
}
