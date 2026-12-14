package com.custom.autotouch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject

class AutoTouchService : AccessibilityService() {

    companion object {
        var instance: AutoTouchService? = null
    }

    val handler = Handler(Looper.getMainLooper())
    lateinit var windowManager: WindowManager
    private var jsScope: Scriptable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val prefs = getSharedPreferences("AutoTouchPrefs", Context.MODE_PRIVATE)
        val jsCode = prefs.getString("user_js_code", MainActivity.DEFAULT_JS_CODE)
            ?: MainActivity.DEFAULT_JS_CODE
        runJsEngine(jsCode)
    }

    fun runJsEngine(code: String) {
        handler.post {
            try {
                callJsFunction("onCleanup")

                val rhino = org.mozilla.javascript.Context.enter()
                rhino.optimizationLevel = -1
                val scope = rhino.initStandardObjects()

                ScriptableObject.putProperty(
                    scope, "service",
                    org.mozilla.javascript.Context.javaToJS(this, scope)
                )
                ScriptableObject.putProperty(
                    scope, "wm",
                    org.mozilla.javascript.Context.javaToJS(windowManager, scope)
                )
                ScriptableObject.putProperty(
                    scope, "handler",
                    org.mozilla.javascript.Context.javaToJS(handler, scope)
                )

                rhino.evaluateString(scope, code, "AutoTouchScript", 1, null)
                jsScope = scope
                callJsFunction("onStart")
            } catch (e: Exception) {
                Toast.makeText(this, "JS 실행 오류: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                org.mozilla.javascript.Context.exit()
            }
        }
    }

    fun callJsFunction(funcName: String) {
        try {
            val scope = jsScope ?: return
            val fn = scope.get(funcName, scope)
            if (fn is Function) {
                val rhino = org.mozilla.javascript.Context.enter()
                rhino.optimizationLevel = -1
                try {
                    fn.call(rhino, scope, scope, emptyArray())
                } finally {
                    org.mozilla.javascript.Context.exit()
                }
            }
        } catch (_: Exception) {
        }
    }

    fun addOverlayView(view: View, params: WindowManager.LayoutParams) {
        windowManager.addView(view, params)
    }

    fun updateOverlayView(view: View, params: WindowManager.LayoutParams) {
        windowManager.updateViewLayout(view, params)
    }

    fun removeOverlayView(view: View) {
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    fun performTouch(x: Float, y: Float, durationMs: Long) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(10L))
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun saveData(key: String, value: String) {
        getSharedPreferences("AutoTouchPrefs", Context.MODE_PRIVATE)
            .edit().putString(key, value).apply()
    }

    fun loadData(key: String, def: String): String {
        return getSharedPreferences("AutoTouchPrefs", Context.MODE_PRIVATE)
            .getString(key, def) ?: def
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        callJsFunction("onCleanup")
        instance = null
    }
}
