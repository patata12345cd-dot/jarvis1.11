package com.demi.jarvis

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/** Derecha: lo que dices tú. Izquierda: lo que responde Jarvis. Azul transparente. */
class Overlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val h = Handler(Looper.getMainLooper())
    private val right = box()
    private val left = box()
    private val hideRight = Runnable { right.visibility = View.GONE }
    private val hideLeft = Runnable { left.visibility = View.GONE }

    private fun box() = TextView(ctx).apply {
        setTextColor(Color.WHITE); textSize = 16f; setPadding(32, 24, 32, 24); visibility = View.GONE
        background = GradientDrawable().apply {
            setColor(0x992196F3.toInt()); cornerRadius = 36f; setStroke(2, 0xCC90CAF9.toInt())
        }
    }

    private fun add(v: View, g: Int) {
        val w = (ctx.resources.displayMetrics.widthPixels * 0.45).toInt()
        val p = WindowManager.LayoutParams(
            w, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = g; x = 16 }
        wm.addView(v, p)
    }

    fun attach() { add(right, Gravity.END or Gravity.CENTER_VERTICAL); add(left, Gravity.START or Gravity.CENTER_VERTICAL) }
    fun detach() { runCatching { wm.removeView(right); wm.removeView(left) } }

    fun showUser(t: String) { right.text = t; right.visibility = View.VISIBLE; h.removeCallbacks(hideRight); h.postDelayed(hideRight, 8000) }
    fun showJarvis(t: String) { left.text = t; left.visibility = View.VISIBLE; h.removeCallbacks(hideLeft); h.postDelayed(hideLeft, 10000) }
    fun setInvisible(inv: Boolean) { val a = if (inv) 0f else 1f; right.alpha = a; left.alpha = a }
}
