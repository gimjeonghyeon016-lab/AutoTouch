package com.custom.autotouch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import org.mozilla.javascript.Function
import org.mozilla.javascript.RhinoException
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import java.io.File

class AutoTouchService : AccessibilityService() {

    companion object {
        var instance: AutoTouchService? = null
        var lastErrorLog: String = "오류 없음"
        var onErrorCallback: ((String) -> Unit)? = null
    }

    val handler = Handler(Looper.getMainLooper())
    lateinit var windowManager: WindowManager
    private var jsScope: Scriptable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            val file = File(filesDir, "user_script.js")
            val jsCode = if (file.exists()) file.readText() else MainActivity.DEFAULT_JS_CODE
            runJsEngine(jsCode)
        } catch (t: Throwable) {
            reportError("초기화 오류: ${t.stackTraceToString()}")
        }
    }

    private fun reportError(msg: String) {
        lastErrorLog = msg
        handler.post {
            onErrorCallback?.invoke(msg)
            Toast.makeText(this, msg.take(150), Toast.LENGTH_LONG).show()
        }
    }

    fun runJsEngine(code: String) {
        handler.post {
            var rhino: org.mozilla.javascript.Context? = null
            try {
                callJsFunction("onCleanup")

                rhino = org.mozilla.javascript.Context.enter()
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
                lastErrorLog = "✅ 정상 실행됨 (오류 없음)"
                onErrorCallback?.invoke(lastErrorLog)
                callJsFunction("onStart")
            } catch (re: RhinoException) {
                val detail = "JS 문법/실행 오류 (줄 ${re.lineNumber()}):\n${re.details()}\n소스: ${re.lineSource()}"
                reportError(detail)
            } catch (t: Throwable) {
                reportError("시스템 오류:\n${t.javaClass.name}: ${t.message}")
            } finally {
                if (rhino != null) {
                    try { org.mozilla.javascript.Context.exit() } catch (_: Throwable) {}
                }
            }
        }
    }

    fun callJsFunction(funcName: String) {
        var rhino: org.mozilla.javascript.Context? = null
        try {
            val scope = jsScope ?: return
            val fn = scope.get(funcName, scope)
            if (fn is Function) {
                rhino = org.mozilla.javascript.Context.enter()
                rhino.optimizationLevel = -1
                fn.call(rhino, scope, scope, emptyArray())
            }
        } catch (re: RhinoException) {
            reportError("함수[$funcName] 오류 (줄 ${re.lineNumber()}):\n${re.details()}")
        } catch (t: Throwable) {
            reportError("함수[$funcName] 시스템 오류:\n${t.message}")
        } finally {
            if (rhino != null) {
                try { org.mozilla.javascript.Context.exit() } catch (_: Throwable) {}
            }
        }
    }

    fun addOverlayView(view: View, params: WindowManager.LayoutParams) {
        windowManager.addView(view, params)
    }

    fun updateOverlayView(view: View, params: WindowManager.LayoutParams) {
        windowManager.updateViewLayout(view, params)
    }

    fun removeOverlayView(view: View) {
        try { windowManager.removeView(view) } catch (_: Throwable) {}
    }

    fun performTouch(x: Float, y: Float, durationMs: Long) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(10L))
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun saveData(key: String, value: String) {
        File(filesDir, "data_$key.txt").writeText(value)
    }

    fun loadData(key: String, def: String): String {
        val f = File(filesDir, "data_$key.txt")
        return if (f.exists()) f.readText() else def
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        callJsFunction("onCleanup")
        instance = null
    }
}
