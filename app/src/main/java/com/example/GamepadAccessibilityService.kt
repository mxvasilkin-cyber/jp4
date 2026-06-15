package com.example

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class GamepadAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var cursorView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    // Cursor position coordinates
    private var cursorX = 0f
    private var cursorY = 0f

    // Screen info
    private var screenWidth = 0
    private var screenHeight = 0
    private var density = 1f

    // Movement state
    private var isLeftPressed = false
    private var isRightPressed = false
    private var isUpPressed = false
    private var isDownPressed = false

    // Speed configuration (dp/frame)
    private var cursorSpeed = 12f
    private var cursorColor = "#00E676" // Neon green by default

    // Game loop handler and runnable
    private val mainHandler = Handler(Looper.getMainLooper())
    private val updateRunnable = object : Runnable {
        override fun run() {
            updateCursorPosition()
            mainHandler.postDelayed(this, 16) // ~60 FPS
        }
    }

    private lateinit var prefs: SharedPreferences

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("gamepad_cursor_prefs", Context.MODE_PRIVATE)
        // Set initial coordinates to the center of the screen
        updateScreenDimensions()
        cursorX = screenWidth / 2f
        cursorY = screenHeight / 2f
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        updateScreenDimensions()
        loadPreferences()
        showCursor()
        mainHandler.post(updateRunnable)
    }

    private fun loadPreferences() {
        cursorSpeed = prefs.getFloat("cursor_speed", 12f)
        cursorColor = prefs.getString("cursor_color", "#00E676") ?: "#00E676"
    }

    private fun updateScreenDimensions() {
        val displayMetrics = resources.displayMetrics
        screenWidth = displayMetrics.widthPixels
        screenHeight = displayMetrics.heightPixels
        density = displayMetrics.density
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateScreenDimensions()
        // Clamp cursor coordinates to the new dimensions
        cursorX = cursorX.coerceIn(0f, screenWidth.toFloat())
        cursorY = cursorY.coerceIn(0f, screenHeight.toFloat())
        updateCursorLayout()
    }

    private fun showCursor() {
        if (cursorView != null) return

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val size = (24 * density).toInt()

        cursorView = View(this).apply {
            background = CursorDrawable(density, cursorColor)
        }

        // TYPE_ACCESSIBILITY_OVERLAY does not require permissions on Android 12
        // because it is added directly by the authorized Accessibility Service.
        val windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY

        layoutParams = WindowManager.LayoutParams(
            size,
            size,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = (cursorX - size / 2).toInt()
            y = (cursorY - size / 2).toInt()
        }

        try {
            windowManager?.addView(cursorView, layoutParams)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateCursorPosition() {
        // Reload options every frame (or via listener, but this is simple and robust)
        loadPreferences()

        var dx = 0f
        var dy = 0f
        val step = cursorSpeed * density

        if (isLeftPressed) dx -= step
        if (isRightPressed) dx += step
        if (isUpPressed) dy -= step
        if (isDownPressed) dy += step

        if (dx != 0f || dy != 0f) {
            cursorX = (cursorX + dx).coerceIn(0f, screenWidth.toFloat())
            cursorY = (cursorY + dy).coerceIn(0f, screenHeight.toFloat())
            updateCursorLayout()
        }
    }

    private fun updateCursorLayout() {
        val view = cursorView ?: return
        val params = layoutParams ?: return
        val size = (24 * density).toInt()

        params.x = (cursorX - size / 2).toInt()
        params.y = (cursorY - size / 2).toInt()

        try {
            // Update drawable styling dynamically if selection color changed
            (view.background as? CursorDrawable)?.updateColor(cursorColor)
            windowManager?.updateViewLayout(view, params)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val action = event.action

        // Intercept standard D-PAD movements
        val isDpad = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> true
            else -> false
        }

        // Intercept standard Confirm / OK / Minus button
        // 8Bitdo Lite SE B8 usually maps to KEYCODE_BUTTON_SELECT (109) or KEYCODE_BUTTON_8 (105) or START.
        // We catch all possibilities to be extremely robust!
        val isSelect = when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_SELECT, // Standard controller Minus/Select (109)
            KeyEvent.KEYCODE_BUTTON_8,      // Standard button mapping (105)
            KeyEvent.KEYCODE_BUTTON_9,      // Standard button mapping (106)
            KeyEvent.KEYCODE_BUTTON_START,  // Start Button (108)
            KeyEvent.KEYCODE_BUTTON_MODE -> true // Mode / Home / Special Buttons
            else -> false
        }

        if (isDpad) {
            val pressed = action == KeyEvent.ACTION_DOWN
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> isUpPressed = pressed
                KeyEvent.KEYCODE_DPAD_DOWN -> isDownPressed = pressed
                KeyEvent.KEYCODE_DPAD_LEFT -> isLeftPressed = pressed
                KeyEvent.KEYCODE_DPAD_RIGHT -> isRightPressed = pressed
            }
            return true // Consumed, prevent system default focus changes in background
        }

        if (isSelect) {
            if (action == KeyEvent.ACTION_DOWN) {
                performClickAtCursor()
            }
            return true // Consumed
        }

        return super.onKeyEvent(event)
    }

    private fun performClickAtCursor() {
        val path = Path().apply {
            moveTo(cursorX, cursorY)
        }
        val stroke = StrokeDescription(path, 0, 50)
        val builder = GestureDescription.Builder().apply {
            addStroke(stroke)
        }

        try {
            dispatchGesture(builder.build(), null, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // No-op: We only filter physical hardware key events
    }

    override fun onInterrupt() {
        // Stop movement if interrupted
        isLeftPressed = false
        isRightPressed = false
        isUpPressed = false
        isDownPressed = false
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(updateRunnable)
        removeCursor()
        super.onDestroy()
    }

    private fun removeCursor() {
        val view = cursorView
        if (view != null) {
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            cursorView = null
        }
    }

    // Beautiful circular drawable for visual representation of virtual pointer
    private class CursorDrawable(
        private val density: Float,
        initialHexColor: String
    ) : Drawable() {

        private val outerStrokePaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 3f * density
            isAntiAlias = true
        }

        private val fillPaint = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = true
            updateColor(initialHexColor)
        }

        private val centerPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        fun updateColor(hex: String) {
            try {
                fillPaint.color = Color.parseColor(hex)
            } catch (e: Exception) {
                fillPaint.color = Color.parseColor("#00E676") // Neon Green fallback
            }
        }

        override fun draw(canvas: Canvas) {
            val cx = bounds.exactCenterX()
            val cy = bounds.exactCenterY()
            val drawRadius = bounds.width() / 2f

            // 1. Draw solid outer black stroke for contrast on any background
            canvas.drawCircle(cx, cy, drawRadius - (1.5f * density), outerStrokePaint)

            // 2. Draw colorful core filled circle
            canvas.drawCircle(cx, cy, drawRadius - (1.5f * density), fillPaint)

            // 3. Draw tiny white center point for extreme target precision
            canvas.drawCircle(cx, cy, 3f * density, centerPaint)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Suppress("DeprecatedCallableAddReplaceWith")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
