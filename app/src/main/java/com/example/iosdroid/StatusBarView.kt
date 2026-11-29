package com.example.iosdroid

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.view.View
import java.text.SimpleDateFormat
import java.util.*

/** iOS-style status bar: time on the left; signal / Wi-Fi / battery-with-percentage on the right. */
class StatusBarView(ctx: Context) : View(ctx) {
    private val d = resources.displayMetrics.density
    private var pct = 100
    private var charging = false
    private var wifi = false
    private var cell = false

    /** true while the launcher is on screen, so the wallpaper shows through. */
    var transparentBg = false
        set(v) { field = v; invalidate() }

    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2 * d; strokeCap = Paint.Cap.ROUND
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x80FFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 1 * d
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 16 * d; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val num = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 9.5f * d; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
    }
    private val fmt = SimpleDateFormat("H:mm", Locale.getDefault())

    private val battReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = readBattery(i)
    }
    private val cm = ctx.getSystemService(ConnectivityManager::class.java)
    private val netCb = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
            wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            cell = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            postInvalidate()
        }
        override fun onLost(n: Network) { wifi = false; cell = false; postInvalidate() }
    }
    private val tick = object : Runnable { override fun run() { invalidate(); postDelayed(this, 1000) } }

    private fun readBattery(i: Intent?) {
        i ?: return
        val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
        val s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        pct = (l * 100f / s).toInt()
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        postInvalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        readBattery(context.registerReceiver(battReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        try { cm.registerDefaultNetworkCallback(netCb) } catch (_: Exception) {}
        post(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        try { context.unregisterReceiver(battReceiver) } catch (_: Exception) {}
        try { cm.unregisterNetworkCallback(netCb) } catch (_: Exception) {}
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        if (!transparentBg) c.drawColor(Color.BLACK)
        val cy = height / 2f

        // time
        c.drawText(fmt.format(Date()), 26 * d, cy + 5.5f * d, txt)

        // battery (rightmost)
        val bw = 26 * d; val bh = 12.5f * d
        val bl = width - 22 * d - bw
        val body = RectF(bl, cy - bh / 2, bl + bw, cy + bh / 2)
        c.drawRoundRect(body, 4 * d, 4 * d, outline)
        c.drawRoundRect(RectF(body.right + 1.5f * d, cy - 2 * d, body.right + 3 * d, cy + 2 * d), 1 * d, 1 * d, Paint(outline).apply { style = Paint.Style.FILL })
        val fillColor = when { charging -> Color.rgb(48, 209, 88); pct <= 20 -> Color.rgb(255, 69, 58); else -> Color.WHITE }
        val inner = RectF(body.left + 1.5f * d, body.top + 1.5f * d, body.right - 1.5f * d, body.bottom - 1.5f * d)
        val fillRight = inner.left + inner.width() * pct / 100f
        c.save(); c.clipRect(inner.left, inner.top, fillRight, inner.bottom)
        white.color = fillColor
        c.drawRoundRect(inner, 2.8f * d, 2.8f * d, white)
        c.restore()
        num.color = if (pct >= 45) Color.BLACK else Color.WHITE
        c.drawText("$pct", body.centerX(), cy + 3.4f * d, num)

        // wifi / cellular bars
        var x = bl - 9 * d
        if (wifi) {
            val wx = x - 8.5f * d; val by = cy + 5 * d
            for (r in floatArrayOf(4f, 8f, 12f)) {
                val rr = r * d
                c.drawArc(RectF(wx - rr, by - rr, wx + rr, by + rr), 225f, 90f, false, line)
            }
            white.color = Color.WHITE
            c.drawCircle(wx, by, 1.5f * d, white)
        } else if (cell) {
            white.color = Color.WHITE
            val base = cy + 6 * d
            for (i in 0..3) {
                val h = (4 + i * 2.7f) * d
                val l = x - 17 * d + i * 4.5f * d
                c.drawRoundRect(RectF(l, base - h, l + 3 * d, base), 0.8f * d, 0.8f * d, white)
            }
        }
    }
}
