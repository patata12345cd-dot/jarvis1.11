package com.demi.jarvis

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Círculo azul pulsante (el "orbe" de Jarvis). */
class OrbView(ctx: Context) : View(ctx) {
    var intensity = 0.6f
        set(v) { field = v; anim.duration = (1900 - 1000 * v).toLong() }
    private var phase = 0f
    private val anim: ValueAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        duration = 1500
        addUpdateListener { phase = it.animatedValue as Float; invalidate() }
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f * resources.displayMetrics.density
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private var coreR = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val cx = w / 2f
        val cy = h / 2f
        coreR = min(w, h) / 2f * 0.40f
        fill.shader = RadialGradient(
            cx, cy, coreR,
            intArrayOf(0xFFE1F5FE.toInt(), 0xFF29B6F6.toInt(), 0xFF0D47A1.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        glow.shader = RadialGradient(cx, cy, coreR * 1.7f, 0x884FC3F7.toInt(), 0x004FC3F7, Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val maxR = min(width, height) / 2f
        for (i in 0..2) {
            val p = (phase + i / 3f) % 1f
            ring.color = 0xFF4FC3F7.toInt()
            ring.alpha = ((1f - p) * 150f * intensity).toInt().coerceIn(0, 255)
            c.drawCircle(cx, cy, coreR + p * (maxR - coreR), ring)
        }
        c.drawCircle(cx, cy, coreR * 1.7f, glow)
        val s = 1f + 0.07f * intensity * sin(2.0 * PI * phase).toFloat()
        c.save(); c.scale(s, s, cx, cy); c.drawCircle(cx, cy, coreR, fill); c.restore()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) { if (!anim.isStarted) anim.start() } else anim.cancel()
    }
}

/** Derecha: lo que decís vos. Izquierda: lo que responde Jarvis. Abajo: el orbe azul. */
class Overlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val h = Handler(Looper.getMainLooper())
    private val right = box()
    private val left = box()
    private val orbView = OrbView(ctx).apply { visibility = View.GONE }
    private var orbState = 0
    private val hideRight = Runnable { right.visibility = View.GONE }
    private val hideLeft = Runnable { left.visibility = View.GONE }
    private val hideOrb = Runnable { orb(0) }

    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    private fun box() = TextView(ctx).apply {
        setTextColor(Color.WHITE); textSize = 15f
        setPadding(dp(14), dp(10), dp(14), dp(10)); visibility = View.GONE
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setShadowLayer(4f, 0f, 1f, 0x66000000)
        background = GradientDrawable().apply {
            setColor(0x992196F3.toInt()); cornerRadius = dp(18).toFloat(); setStroke(dp(1), 0xCC90CAF9.toInt())
        }
    }

    private fun add(v: View, g: Int, w: Int, hgt: Int, xOff: Int, yOff: Int) {
        val p = WindowManager.LayoutParams(
            w, hgt, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = g; x = xOff; y = yOff }
        wm.addView(v, p)
    }

    fun attach() {
        val w = (ctx.resources.displayMetrics.widthPixels * 0.45).toInt()
        val wrap = WindowManager.LayoutParams.WRAP_CONTENT
        add(right, Gravity.END or Gravity.CENTER_VERTICAL, w, wrap, dp(12), 0)
        add(left, Gravity.START or Gravity.CENTER_VERTICAL, w, wrap, dp(12), 0)
        add(orbView, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, dp(190), dp(190), 0, dp(8))
    }

    fun detach() {
        h.removeCallbacksAndMessages(null)
        runCatching { wm.removeView(right); wm.removeView(left); wm.removeView(orbView) }
    }

    fun showUser(t: String) { right.text = t; right.visibility = View.VISIBLE; h.removeCallbacks(hideRight); h.postDelayed(hideRight, 8000) }
    fun showJarvis(t: String, ms: Long = 10000) { left.text = t; left.visibility = View.VISIBLE; h.removeCallbacks(hideLeft); h.postDelayed(hideLeft, ms) }

    /** 0 = oculto, 1 = escuchando, 2 = hablando */
    fun orb(state: Int) {
        h.removeCallbacks(hideOrb)
        if (state == 0) {
            if (orbState != 0) {
                orbView.animate().alpha(0f).setDuration(300).withEndAction { if (orbState == 0) orbView.visibility = View.GONE }.start()
            }
            orbState = 0
            return
        }
        orbView.intensity = if (state == 2) 1f else 0.55f
        if (orbState == 0) {
            orbView.alpha = 0f; orbView.visibility = View.VISIBLE
            orbView.animate().alpha(1f).setDuration(250).start()
        }
        orbState = state
        h.postDelayed(hideOrb, if (state == 2) 30000 else 12000)
    }

    fun setInvisible(inv: Boolean) {
        val a = if (inv) 0f else 1f
        right.alpha = a; left.alpha = a
        orbView.animate().cancel(); orbView.alpha = a
    }
}
