package com.senior.scrollstop.ui

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.senior.scrollstop.service.Diagnostics

/**
 * Diagnostics: a small strip at the top of the screen showing what ScrollStop sees, live, while
 * you use Instagram or YouTube. It can't be touched, so taps go straight through to the app.
 */
class StatusHud(private val service: AccessibilityService) {

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var view: TextView? = null
    private val refresh = { main.post(::render) ; Unit }

    fun setShown(shown: Boolean) {
        if (shown && view == null) show() else if (!shown && view != null) hide()
    }

    private fun show() {
        val density = service.resources.displayMetrics.density
        val text = TextView(service).apply {
            setTextColor(0xFFE9E6F5.toInt())
            setBackgroundColor(0xCC15132A.toInt())
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            val pad = (6 * density).toInt()
            setPadding(pad * 2, pad, pad * 2, pad)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (36 * density).toInt()
        }
        windowManager.addView(text, params)
        view = text
        Diagnostics.addListener(refresh)
        render()
    }

    private fun render() {
        val text = view ?: return
        val last = Diagnostics.events().lastOrNull()?.let { "\nLast: $it" }.orEmpty()
        text.text = Diagnostics.describe().joinToString("\n") + last
    }

    fun hide() {
        Diagnostics.removeListener(refresh)
        val existing = view ?: return
        view = null
        runCatching { windowManager.removeView(existing) }
    }
}
