package com.custom.autotouch

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var codeEditor: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scriptFile = File(filesDir, "user_script.js")

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 50, 36, 50)
        }

        val title = TextView(this).apply {
            text = "AutoTouch JS 스크립트 엔진 v2.2"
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

        val btnPasteApply = Button(this).apply {
            text = "📋 클립보드에 복사한 JS 코드 바로 적용 (추천)"
            setBackgroundColor(0xFF2563EB.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clipText = cm.primaryClip?.getItemAt(0)?.text?.toString()
                if (!clipText.isNullOrBlank()) {
                    scriptFile.writeText(clipText)
                    codeEditor.setText(clipText.take(2000))
                    AutoTouchService.instance?.runJsEngine(clipText)
                    Toast.makeText(this@MainActivity, "클립보드 코드 적용 완료!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "클립보드가 비어 있습니다.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val label = TextView(this).apply {
            text = "\n[직접 코드 편집기 (짧은 코드 수정용)]"
            textSize = 13f
            setPadding(0, 16, 0, 8)
        }

        codeEditor = EditText(this).apply {
            minLines = 12
            textSize = 12f
            setBackgroundColor(0xFF1A1C23.toInt())
            setTextColor(0xFFE2E8F0.toInt())
            setPadding(20, 20, 20, 20)
            val current = if (scriptFile.exists()) scriptFile.readText() else DEFAULT_JS_CODE
            setText(current.take(3000))
        }

        val btnApply = Button(this).apply {
            text = "3. 에디터 코드 저장 및 실행"
            setOnClickListener {
                val code = codeEditor.text.toString()
                scriptFile.writeText(code)
                AutoTouchService.instance?.runJsEngine(code)
                Toast.makeText(this@MainActivity, "저장 및 실행 완료!", Toast.LENGTH_SHORT).show()
            }
        }

        val btnReset = Button(this).apply {
            text = "기본 코드로 초기화"
            setOnClickListener {
                scriptFile.writeText(DEFAULT_JS_CODE)
                codeEditor.setText(DEFAULT_JS_CODE)
                AutoTouchService.instance?.runJsEngine(DEFAULT_JS_CODE)
                Toast.makeText(this@MainActivity, "초기화 완료", Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(title)
        layout.addView(btnOverlay)
        layout.addView(btnAccess)
        layout.addView(btnPasteApply)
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
