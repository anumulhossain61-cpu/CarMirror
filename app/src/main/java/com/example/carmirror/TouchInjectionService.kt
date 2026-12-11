package com.example.carmirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class TouchInjectionService : AccessibilityService() {

    companion object {
        var instance: TouchInjectionService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    fun injectTap(carX: Float, carY: Float, carWidth: Float = 800f, carHeight: Float = 480f) {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val bounds = wm.currentWindowMetrics.bounds
        val mappedX = (carX / carWidth) * bounds.width().toFloat()
        val mappedY = (carY / carHeight) * bounds.height().toFloat()

        val path = Path().apply { moveTo(mappedX, mappedY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            .build()
        dispatchGesture(gesture, null, null)
    }

    fun injectSwipe(x1: Float, y1: Float, x2: Float, y2: Float, carWidth: Float = 800f, carHeight: Float = 480f) {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val bounds = wm.currentWindowMetrics.bounds
        val phoneWidth = bounds.width().toFloat()
        val phoneHeight = bounds.height().toFloat()

        val path = Path().apply {
            moveTo((x1 / carWidth) * phoneWidth, (y1 / carHeight) * phoneHeight)
            lineTo((x2 / carWidth) * phoneWidth, (y2 / carHeight) * phoneHeight)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 200))
            .build()
        dispatchGesture(gesture, null, null)
    }
}
