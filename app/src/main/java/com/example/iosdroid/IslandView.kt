package com.example.iosdroid

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.min

/** Draws the Dynamic Island pill: grows from the camera cutout, shows content, shrinks back. */
class IslandView(ctx: Context) : View(ctx) {
    enum class Kind { CHARGING, EARBUDS, UNPLUGGED }

    companion object {
        /** Distance from top of the screen to the pill, in dp. Tweak to line up with your camera hole. */
        const val TOP_MARGIN_DP = 10f
        const val COMPACT_DP = 36f
        const val WIDE_DP = 330f
        const val TALL_DP = 78f
    }

    private val d = resources.displayMetrics.density
    private var p = 0f
    private var ring = 0f
    private var shown = false
    private var kind = Kind.CHARGING
    private var title = ""
    private var sub = ""
    private var right = ""

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4 * d; color = 0x33FFFFFF }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4 * d; strokeCap = Paint.Cap.ROUND }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val green = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(48, 209, 88) }
    private val t1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 17 * d; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val t2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(154, 154, 159); textSize = 12.5f * d }
    private val tr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 21 * d; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.RIGHT
    }

    private val handler = Handler(Looper.getMainLooper())
    private var grow: ValueAnimator? = null
    private var ringAnim: ValueAnimator? = null
    private val hideRunnable = Runnable { collapse() }

    fun show(kind: Kind, title: String, sub: String, right: String, level: Float, holdMs: Long = 3600) {
        handler.removeCallbacks(hideRunnable)
        grow?.cancel(); ringAnim?.cancel()
        this.kind = kind; this.title = title; this.sub = sub; this.right = right
        shown = true; ring = 0f
        grow = ValueAnimator.ofFloat(p, 1f).apply {
            duration = 520; interpolator = OvershootInterpolator(1.15f)
            addUpdateListener { p = it.animatedValue as Float; invalidate() }; start()
        }
        ringAnim = ValueAnimator.ofFloat(0f, level.coerceIn(0f, 1f)).apply {
            startDelay = 260; duration = 950; interpolator = DecelerateInterpolator()
            addUpdateListener { ring = it.animatedValue as Float; invalidate() }; start()
        }
        handler.postDelayed(hideRunnable, holdMs)
    }

    private fun collapse() {
        grow?.cancel()
        grow = ValueAnimator.ofFloat(p, 0f).apply {
            duration = 380; interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { p = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: Animator) { if (p <= 0.01f) { shown = false; invalidate() } }
            })
            start()
        }
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    override fun onDraw(c: Canvas) {
        if (!shown) return
        val cx = width / 2f
        val w = lerp(COMPACT_DP * d, WIDE_DP * d, p)
        val h = lerp(COMPACT_DP * d, TALL_DP * d, p)
        val top = TOP_MARGIN_DP * d
        val r = RectF(cx - w / 2, top, cx + w / 2, top + h)
        val rad = min(h / 2, 39 * d)
        c.drawRoundRect(r, rad, rad, bg)

        val a = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
        if (a <= 0f) return
        val al = (a * 255).toInt()
        val icx = r.left + 38 * d
        val icy = r.centerY()

        when (kind) {
            Kind.CHARGING -> {
                track.alpha = (al * 0.2f).toInt()
                c.drawCircle(icx, icy, 20 * d, track)
                arc.color = Color.rgb(48, 209, 88); arc.alpha = al
                c.drawArc(RectF(icx - 20 * d, icy - 20 * d, icx + 20 * d, icy + 20 * d), -90f, 360f * ring, false, arc)
                green.alpha = al
                val s = d
                val bolt = Path().apply {
                    moveTo(icx + 1.5f * s, icy - 10 * s); lineTo(icx - 6 * s, icy + 1 * s); lineTo(icx - 1 * s, icy + 1 * s)
                    lineTo(icx - 2.5f * s, icy + 10 * s); lineTo(icx + 6 * s, icy - 2 * s); lineTo(icx + 1 * s, icy - 2 * s); close()
                }
                c.drawPath(bolt, green)
                tr.color = Color.rgb(48, 209, 88)
            }
            Kind.UNPLUGGED -> {
                track.alpha = (al * 0.2f).toInt()
                c.drawCircle(icx, icy, 20 * d, track)
                arc.color = Color.WHITE; arc.alpha = al
                c.drawArc(RectF(icx - 20 * d, icy - 20 * d, icx + 20 * d, icy + 20 * d), -90f, 360f * ring, false, arc)
                white.alpha = al
                c.drawRoundRect(RectF(icx - 6 * d, icy - 4 * d, icx + 6 * d, icy + 6 * d), 2 * d, 2 * d, white)
                c.drawRect(icx - 3 * d, icy - 9 * d, icx - 1.5f * d, icy - 4 * d, white)
                c.drawRect(icx + 1.5f * d, icy - 9 * d, icx + 3 * d, icy - 4 * d, white)
                tr.color = Color.WHITE
            }
            Kind.EARBUDS -> {
                track.alpha = (al * 0.2f).toInt()
                c.drawCircle(icx, icy, 20 * d, track)
                white.alpha = al
                for (sgn in intArrayOf(-1, 1)) {
                    val ex = icx + sgn * 8 * d
                    c.drawCircle(ex, icy - 6 * d, 6 * d, white)
                    val sx = if (sgn < 0) ex - 3 * d else ex
                    c.drawRoundRect(RectF(sx, icy - 6 * d, sx + 3 * d, icy + 10 * d), 1.5f * d, 1.5f * d, white)
                }
                // connection pulse ring
                arc.color = Color.rgb(10, 132, 255); arc.alpha = al
                c.drawArc(RectF(icx - 20 * d, icy - 20 * d, icx + 20 * d, icy + 20 * d), -90f, 360f * ring, false, arc)
            }
        }

        t1.alpha = al; t2.alpha = al
        val tx = icx + 20 * d + 14 * d
        val maxW = r.right - tx - (if (right.isNotEmpty()) 80 * d else 20 * d)
        c.drawText(TextUtils.ellipsize(title, t1, maxW), tx, icy - 1 * d, t1)
        c.drawText(sub, tx, icy + 17 * d, t2)
        if (right.isNotEmpty()) { tr.alpha = al; c.drawText(right, r.right - 24 * d, icy + 8 * d, tr) }
    }
}

private object TextUtils {
    fun ellipsize(s: String, p: Paint, maxW: Float): String =
        android.text.TextUtils.ellipsize(s, android.text.TextPaint(p), maxW, android.text.TextUtils.TruncateAt.END).toString()
}
