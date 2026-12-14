package com.custom.autotouch

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var codeEditor: EditText
    private lateinit var errorLogView: TextView
    private lateinit var scriptFile: File

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = result.data?.data
            if (uri != null) {
                try {
                    val content = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                    if (!content.isNullOrBlank()) {
                        scriptFile.writeText(content, Charsets.UTF_8)
                        codeEditor.setText(content.take(1500))
                        AutoTouchService.instance?.runJsEngine(content)
                        Toast.makeText(this, "파일 적용 완료! (${content.length}자)", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    errorLogView.text = "파일 읽기 오류: ${e.message}"
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scriptFile = File(filesDir, "user_script.js")

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 50, 36, 50)
        }

        val title = TextView(this).apply {
            text = "AutoTouch JS 스크립트 엔진 v2.4"
            textSize = 20f
            setPadding(0, 0, 0, 20)
        }

        val btnOverlay = Button(this).apply {
            text = "1. 다른 앱 위에 표시 권한"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        val btnAccess = Button(this).apply {
            text = "2. 접근성 서비스 권한"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnLoadFile = Button(this).apply {
            text = "📂 .txt / .js 파일 선택해서 바로 적용"
            setBackgroundColor(0xFF10B981.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                filePickerLauncher.launch(intent)
            }
        }

        val btnPasteApply = Button(this).apply {
            text = "📋 클립보드 코드 바로 적용 (짧은 코드용)"
            setBackgroundColor(0xFF2563EB.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()
                if (!clipText.isNullOrBlank()) {
                    scriptFile.writeText(clipText, Charsets.UTF_8)
                    codeEditor.setText(clipText.take(1500))
                    AutoTouchService.instance?.runJsEngine(clipText)
                }
            }
        }

        // 상세 에러 로그 출력 박스
        errorLogView = TextView(this).apply {
            text = AutoTouchService.lastErrorLog
            textSize = 12f
            setBackgroundColor(0xFF3B1219.toInt())
            setTextColor(0xFFFCA5A5.toInt())
            setPadding(20, 16, 20, 16)
            setTextIsSelectable(true)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 16, 0, 8) }
            layoutParams = lp
        }

        AutoTouchService.onErrorCallback = { msg ->
            errorLogView.text = msg
        }

        val label = TextView(this).apply {
            text = "[직접 코드 편집기]"
            textSize = 13f
            setPadding(0, 12, 0, 8)
        }

        codeEditor = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSingleLine = false
            setHorizontallyScrolling(true)
            minLines = 10
            textSize = 12f
            setBackgroundColor(0xFF1A1C23.toInt())
            setTextColor(0xFFE2E8F0.toInt())
            setPadding(20, 20, 20, 20)
            val current = if (scriptFile.exists()) scriptFile.readText(Charsets.UTF_8) else DEFAULT_JS_CODE
            setText(current.take(2000))
        }

        val btnApply = Button(this).apply {
            text = "3. 에디터 코드 저장 및 실행"
            setOnClickListener {
                val code = codeEditor.text.toString()
                scriptFile.writeText(code, Charsets.UTF_8)
                AutoTouchService.instance?.runJsEngine(code)
            }
        }

        val btnReset = Button(this).apply {
            text = "기본 코드로 초기화"
            setOnClickListener {
                scriptFile.writeText(DEFAULT_JS_CODE, Charsets.UTF_8)
                codeEditor.setText(DEFAULT_JS_CODE)
                AutoTouchService.instance?.runJsEngine(DEFAULT_JS_CODE)
            }
        }

        layout.addView(title)
        layout.addView(btnOverlay)
        layout.addView(btnAccess)
        layout.addView(btnLoadFile)
        layout.addView(btnPasteApply)
        layout.addView(errorLogView)
        layout.addView(label)
        layout.addView(codeEditor)
        layout.addView(btnApply)
        layout.addView(btnReset)
        scroll.addView(layout)
        setContentView(scroll)
    }

    companion object {
        val DEFAULT_JS_CODE = """
var floatingBar = null;

function onStart() {
    var LinearLayout = Packages.android.widget.LinearLayout;
    var Button = Packages.android.widget.Button;
    var Gravity = Packages.android.view.Gravity;
    var MotionEvent = Packages.android.view.MotionEvent;
    var WindowManager = Packages.android.view.WindowManager;
    var PixelFormat = Packages.android.graphics.PixelFormat;

    floatingBar = new LinearLayout(service);
    floatingBar.setOrientation(LinearLayout.HORIZONTAL);
    floatingBar.setBackgroundColor(0xDD1A1A1A);
    floatingBar.setPadding(12, 10, 12, 10);

    var btnRun = new Button(service);
    btnRun.setText("▶ 실행");
    btnRun.setOnClickListener(new Packages.android.view.View.OnClickListener({
        onClick: function(v) {
            service.performTouch(500, 1000, 40);
        }
    }));

    var btnMove = new Button(service);
    btnMove.setText("✥ 이동");

    var btnClose = new Button(service);
    btnClose.setText("✕");
    btnClose.setOnClickListener(new Packages.android.view.View.OnClickListener({
        onClick: function(v) {
            onCleanup();
        }
    }));

    var params = new WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    );
    params.gravity = Gravity.TOP | Gravity.START;
    params.x = 50;
    params.y = 250;

    var initX = 0, initY = 0, touchX = 0, touchY = 0;
    btnMove.setOnTouchListener(new Packages.android.view.View.OnTouchListener({
        onTouch: function(v, event) {
            var act = event.getAction();
            if (act == MotionEvent.ACTION_DOWN) {
                initX = params.x; initY = params.y;
                touchX = event.getRawX(); touchY = event.getRawY();
                return true;
            } else if (act == MotionEvent.ACTION_MOVE) {
                params.x = initX + Math.round(event.getRawX() - touchX);
                params.y = initY + Math.round(event.getRawY() - touchY);
                service.updateOverlayView(floatingBar, params);
                return true;
            }
            return false;
        }
    }));

    floatingBar.addView(btnRun);
    floatingBar.addView(btnMove);
    floatingBar.addView(btnClose);
    service.addOverlayView(floatingBar, params);
}

function onCleanup() {
    if (floatingBar != null) {
        service.removeOverlayView(floatingBar);
        floatingBar = null;
    }
}
        """.trimIndent()
    }
}
