package com.custom.autotouch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

class AutoTouchService : AccessibilityService() {

    companion object {
        var instance: AutoTouchService? = null
    }

    private lateinit var windowManager: WindowManager
    private var floatingView: View? = null
    private var currentScript: String = MainActivity.DEFAULT_SCRIPT
    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        val prefs = getSharedPreferences("AutoTouchPrefs", Context.MODE_PRIVATE)
        currentScript = prefs.getString("user_script", MainActivity.DEFAULT_SCRIPT) ?: MainActivity.DEFAULT_SCRIPT
        showFloatingWidget()
    }

    fun reloadScript(newScript: String) {
        currentScript = newScript
    }

    private fun showFloatingWidget() {
        if (floatingView != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xCC222222.toInt())
            setPadding(16, 16, 16, 16)
        }

        val btnPlay = Button(this).apply {
            text = "▶ 실행"
            setOnClickListener {
                executeCompiledTimeline()
            }
        }

        val btnDragHandle = Button(this).apply {
            text = "✥ 이동"
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 300
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        btnDragHandle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        container.addView(btnPlay)
        container.addView(btnDragHandle)
        floatingView = container
        windowManager.addView(container, params)
    }

    private fun evalNumber(expr: String, vars: Map<String, Double>): Long {
        val clean = expr.trim()
        vars[clean]?.let { return it.toLong() }
        clean.toDoubleOrNull()?.let { return it.toLong() }
        var replaced = clean
        for ((k, v) in vars) {
            replaced = replaced.replace(Regex("\\b$k\\b"), v.toString())
        }
        return try {
            if (replaced.contains("+")) {
                replaced.split("+").sumOf { it.trim().toDouble() }.toLong()
            } else if (replaced.contains("*")) {
                replaced.split("*").map { it.trim().toDouble() }.reduce { acc, d -> acc * d }.toLong()
            } else {
                replaced.toDouble().toLong()
            }
        } catch (e: Exception) {
            100L
        }
    }

    private fun executeCompiledTimeline() {
        try {
            val root = JSONObject(currentScript)
            val varsObj = root.optJSONObject("variables") ?: JSONObject()
            val vars = mutableMapOf<String, Double>()
            varsObj.keys().forEach { key -> vars[key] = varsObj.getDouble(key) }

            val funcsObj = root.optJSONObject("functions") ?: JSONObject()
            val mainArr = root.getJSONArray("main_timeline")

            val flattenedActions = mutableListOf<Pair<Long, JSONObject>>()
            flattenTrack(mainArr, 0L, vars, funcsObj, flattenedActions)

            for ((absStart, action) in flattenedActions) {
                handler.postDelayed({
                    dispatchSingleAction(action, vars)
                }, absStart)
            }
            Toast.makeText(this, "시나리오 실행 (${flattenedActions.size}개 동작)", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "코드 문법 오류: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun flattenTrack(
        arr: JSONArray,
        baseOffset: Long,
        vars: Map<String, Double>,
        funcs: JSONObject,
        out: MutableList<Pair<Long, JSONObject>>
    ) {
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val start = baseOffset + evalNumber(item.optString("start", "0"), vars)
            if (item.getString("type") == "call") {
                val funcName = item.getString("func")
                if (funcs.has(funcName)) {
                    flattenTrack(funcs.getJSONArray(funcName), start, vars, funcs, out)
                }
            } else {
                out.add(Pair(start, item))
            }
        }
    }

    private fun dispatchSingleAction(action: JSONObject, vars: Map<String, Double>) {
        val builder = GestureDescription.Builder()
        when (action.getString("type")) {
            "touch" -> {
                val x = action.getDouble("x").toFloat()
                val y = action.getDouble("y").toFloat()
                val dur = evalNumber(action.optString("duration", "50"), vars).coerceAtLeast(10L)
                val path = Path().apply { moveTo(x, y) }
                builder.addStroke(GestureDescription.StrokeDescription(path, 0L, dur))
                dispatchGesture(builder.build(), null, null)
            }
            "drag" -> {
                val pts = action.getJSONArray("points")
                if (pts.length() == 0) return
                executeKeypointChain(pts, 0, null, vars)
            }
        }
    }

    private fun executeKeypointChain(
        pts: JSONArray,
        index: Int,
        prevStroke: GestureDescription.StrokeDescription?,
        vars: Map<String, Double>
    ) {
        if (index >= pts.length()) return
        val cur = pts.getJSONObject(index)
        val x1 = cur.getDouble("x").toFloat()
        val y1 = cur.getDouble("y").toFloat()
        val hold = evalNumber(cur.optString("hold", "0"), vars)
        val move = evalNumber(cur.optString("move", "0"), vars)
        val hasNext = index + 1 < pts.length()

        var stroke = prevStroke
        if (hold > 0) {
            val holdPath = Path().apply { moveTo(x1, y1) }
            stroke = if (stroke == null) {
                GestureDescription.StrokeDescription(holdPath, 0L, hold, hasNext || move > 0)
            } else {
                stroke.continueStroke(holdPath, 0L, hold, hasNext || move > 0)
            }
        }

        if (hasNext) {
            val next = pts.getJSONObject(index + 1)
            val x2 = next.getDouble("x").toFloat()
            val y2 = next.getDouble("y").toFloat()
            val moveDur = move.coerceAtLeast(20L)
            val movePath = Path().apply {
                moveTo(x1, y1)
                lineTo(x2, y2)
            }
            val isLast = (index + 1 == pts.length() - 1) && evalNumber(next.optString("hold", "0"), vars) == 0L
            stroke = if (stroke == null) {
                GestureDescription.StrokeDescription(movePath, 0L, moveDur, !isLast)
            } else {
                stroke.continueStroke(movePath, 0L, moveDur, !isLast)
            }
        }

        if (stroke != null) {
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (hasNext) {
                        executeKeypointChain(pts, index + 1, stroke, vars)
                    }
                }
            }, null)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        super.onDestroy()
        floatingView?.let { windowManager.removeView(it) }
        instance = null
    }
}
