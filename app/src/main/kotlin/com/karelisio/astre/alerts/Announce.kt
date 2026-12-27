package com.karelisio.astre.alerts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.karelisio.astre.MainActivity
import com.karelisio.astre.R
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.PassPoint
import com.karelisio.astre.astro.PassSight
import com.karelisio.astre.astro.cardinal
import com.karelisio.astre.astro.path
import com.karelisio.astre.sky.STATION
import com.karelisio.astre.sky.drawDome
import com.karelisio.astre.ui.asHour
import com.karelisio.astre.ui.durationText
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal const val CHANNEL = "passages"

/** Dans l'intention qui ouvre l'appli : début du passage à montrer, en millisecondes. */
internal const val EXTRA_PASS = "passage"

/** Annonce un passage. `cover` : nuages prévus, en pourcentage, ou null. Sans autorisation, le système l'ignore. */
internal fun announce(context: Context, pass: IssPass, sight: PassSight, cover: Int?, place: String) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL, context.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH).apply { description = context.getString(R.string.alert_channel_about) },
    )
    val now = System.currentTimeMillis()
    val start = sight.start.epochMillis
    val end = sight.end.epochMillis
    val sky = when {
        cover == null -> context.getString(R.string.alert_unknown)
        cover <= 25 -> context.getString(R.string.alert_clear, place)
        else -> context.getString(R.string.alert_partly, place)
    }
    val text = context.getString(R.string.alert_text, durationText(sight.duration), sight.path(), sky)
    val open = Intent(context, MainActivity::class.java).putExtra(EXTRA_PASS, start).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    manager.notify(
        1,
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_station)
            .setColor(context.getColor(R.color.night))
            .setContentTitle(if (now < start) context.getString(R.string.alert_title, start.asHour()) else context.getString(R.string.alert_title_now, end.asHour()))
            .setContentText(text)
            .setStyle(Notification.BigPictureStyle().bigPicture(passPicture(context, pass, sight)).setSummaryText(text).setContentDescription(text))
            .setCategory(Notification.CATEGORY_EVENT)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            // Le temps restant avant qu'elle n'apparaisse ; plus rien à dire une fois passée.
            .setWhen(start).setShowWhen(true).setUsesChronometer(now < start).setChronometerCountDown(true)
            .setTimeoutAfter((end - now).coerceAtLeast(1000))
            .build(),
    )
}

/** Le chemin de l'ISS dans un ciel de crépuscule : où et quand elle apparaît, culmine et disparaît. */
internal fun passPicture(context: Context, pass: IssPass, sight: PassSight): Bitmap {
    val width = 1080f
    val height = 540f
    val dp = 2.6f
    val bitmap = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val ground = height - 78
    paint.shader = LinearGradient(0f, 0f, 0f, ground, intArrayOf(0xFF090D22.toInt(), 0xFF1B2350.toInt(), 0xFF4A3E78.toInt(), 0xFFB4687A.toInt()), floatArrayOf(0f, .5f, .82f, 1f), Shader.TileMode.CLAMP)
    canvas.drawPaint(paint)
    paint.shader = null
    val random = Random(7)
    repeat(90) {
        val y = random.nextFloat() * ground * .75f
        paint.color = ((1 - y / ground) * 190 * random.nextFloat()).toInt() shl 24 or 0xFFFFFF
        canvas.drawCircle(random.nextFloat() * width, y, .8f + 1.8f * random.nextFloat(), paint)
    }
    val hills = Path().apply {
        moveTo(0f, height)
        for (x in 0..1080 step 12) lineTo(x.toFloat(), ground - 15 - 8 * sin(x / 97f) - 6 * sin(x / 41f + 1))
        lineTo(width, height)
    }
    paint.color = 0xFF0A0D1C.toInt()
    canvas.drawPath(hills, paint)
    val radius = ground - 40
    drawDome(canvas, pass, width / 2, ground, radius, dp, STATION or 0xFF000000.toInt(), 0x38FFFFFF)
    val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = context.resources.getFont(R.font.jost)
        fontVariationSettings = "'wght' 600"
        color = 0xFFF2F4FF.toInt()
        textSize = 34f
        textAlign = Paint.Align.CENTER
    }
    fun label(point: PassPoint, below: Boolean) {
        val i = ((point.epochMillis - pass.time(0)).toFloat() / (pass.time(1) - pass.time(0))).toInt().coerceIn(0, IssPass.TRACK - 1)
        val x = width / 2 + radius * pass.across(i)
        val words = if (below) "${point.epochMillis.asHour()} · ${cardinal(point.azimuth)}" else "${point.altitude.roundToInt()}°"
        val half = text.measureText(words) / 2 + 24
        canvas.drawText(words, x.coerceIn(half, width - half), if (below) height - 26 else ground - radius * pass.track[3 * i + 2] + 58, text)
    }
    label(sight.start, true)
    label(sight.end, true)
    label(sight.top, false)
    return bitmap
}
