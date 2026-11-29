package com.senior.scrollstop.ui

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Premium "hide the buttons": a plain patch in the tab bar's colour, drawn as an accessibility
 * overlay exactly over the Reels or Shorts button. Android doesn't let one app change another's
 * screen, so covering the button (and swallowing taps on it) is the closest thing to removing it.
 */
class TabCover(private val service: AccessibilityService) {

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var params: WindowManager.LayoutParams? = null

    val isShowing: Boolean get() = view != null

    @SuppressLint("ClickableViewAccessibility")
    fun cover(bounds: Rect, color: Int) {
        if (bounds.isEmpty) return hide()
        val existing = view
        val layout = params
        if (existing != null && layout != null) {
            existing.setBackgroundColor(color)
            if (layout.x != bounds.left || layout.y != bounds.top || layout.width != bounds.width() || layout.height != bounds.height()) {
                layout.x = bounds.left
                layout.y = bounds.top
                layout.width = bounds.width()
                layout.height = bounds.height()
                runCatching { windowManager.updateViewLayout(existing, layout) }
            }
            return
        }
        val patch = View(service).apply {
            setBackgroundColor(color)
            // Taps on the hidden button go nowhere.
            setOnTouchListener { _, _ -> true }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val newParams = WindowManager.LayoutParams(
            bounds.width(),
            bounds.height(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bounds.left
            y = bounds.top
        }
        windowManager.addView(patch, newParams)
        view = patch
        params = newParams
    }

    fun hide() {
        val existing = view ?: return
        view = null
        params = null
        runCatching { windowManager.removeView(existing) }
    }
}
