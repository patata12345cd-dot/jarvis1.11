package com.demi.jarvis

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class JarvisAccessibility : AccessibilityService() {
    companion object { var instance: JarvisAccessibility? = null }
    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    /** Toca el primer botón visible cuya descripción coincide exactamente (ej: "Enviar" en WhatsApp). */
    fun clickByDesc(vararg descs: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val wanted = descs.map { norm(it) }
        fun walk(n: AccessibilityNodeInfo?): Boolean {
            if (n == null) return false
            val d = n.contentDescription?.toString()?.let { norm(it) }
            if (d != null && n.isVisibleToUser && wanted.any { it == d }) {
                var t: AccessibilityNodeInfo? = n
                while (t != null && !t.isClickable) t = t.parent
                if (t != null && t.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            for (i in 0 until n.childCount) if (walk(n.getChild(i))) return true
            return false
        }
        return walk(root)
    }

    /** Texto visible en la pantalla, de arriba hacia abajo (no lee campos de contraseña). */
    fun screenText(): String {
        val root = rootInActiveWindow ?: return ""
        val out = ArrayList<String>()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || !n.isVisibleToUser || n.isPassword) return
            val t = n.text?.toString()?.trim().orEmpty()
            if (t.length >= 2 && t.any { it.isLetter() } && (out.isEmpty() || out.last() != t)) out.add(t)
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(root)
        return out.joinToString("\n")
    }
}
