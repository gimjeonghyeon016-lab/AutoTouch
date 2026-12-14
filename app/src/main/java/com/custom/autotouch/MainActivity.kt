package com.custom.autotouch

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

class MainActivity : AppCompatActivity() {

    private lateinit var scriptEditor: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("AutoTouchPrefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 60)
        }

        val title = TextView(this).apply {
            text = "AutoTouch 커스텀 엔진 v1.0"
            textSize = 22f
            setPadding(0, 0, 0, 30)
        }

        val btnOverlay = Button(this).apply {
            text = "1. 다른 앱 위에 표시 권한 허용"
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        val btnAccessibility = Button(this).apply {
            text = "2. 접근성 서비스 권한 켜기 (필수)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val editorLabel = TextView(this).apply {
            text = "\n[앱 내 직접 수정 가능한 시나리오 & 변수 코드]\n(변수 a, 함수축, 멀티터치, 키포인트 드래그 설정)"
            textSize = 14f
            setPadding(0, 20, 0, 10)
        }

        scriptEditor = EditText(this).apply {
            minLines = 14
            textSize = 13f
            setBackgroundColor(0xFF1E1E1E.toInt())
            setTextColor(0xFFD4D4D4.toInt())
            setPadding(24, 24, 24, 24)
            setText(prefs.getString("user_script", DEFAULT_SCRIPT))
        }

        val btnSave = Button(this).apply {
            text = "3. 수정한 코드 저장 및 즉시 반영"
            setOnClickListener {
                val code = scriptEditor.text.toString()
                prefs.edit().putString("user_script", code).apply()
                AutoTouchService.instance?.reloadScript(code)
                Toast.makeText(this@MainActivity, "저장 완료! 플로팅 아이콘으로 실행하세요.", Toast.LENGTH_SHORT).show()
            }
        }

        val btnReset = Button(this).apply {
            text = "기본 예제 코드로 초기화"
            setOnClickListener {
                scriptEditor.setText(DEFAULT_SCRIPT)
                prefs.edit().putString("user_script", DEFAULT_SCRIPT).apply()
                AutoTouchService.instance?.reloadScript(DEFAULT_SCRIPT)
                Toast.makeText(this@MainActivity, "초기화 완료", Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(title)
        layout.addView(btnOverlay)
        layout.addView(btnAccessibility)
        layout.addView(editorLabel)
        layout.addView(scriptEditor)
        layout.addView(btnSave)
        layout.addView(btnReset)
        scroll.addView(layout)

        setContentView(scroll)
    }

    companion object {
        val DEFAULT_SCRIPT = """
{
  "variables": {
    "a": 30,
    "run_time": 2500,
    "move_time": 600
  },
  "functions": {
    "dodge_combo": [
      { "type": "touch", "start": "0", "x": 850, "y": 1600, "duration": "a" },
      { "type": "drag", "start": "100", "points": [
          {"x": 250, "y": 1700, "hold": 50, "move": "move_time"},
          {"x": 450, "y": 1700, "hold": 100, "move": 0}
        ]
      }
    ]
  },
  "main_timeline": [
    { "type": "touch", "start": "0", "x": 900, "y": 1400, "duration": "run_time" },
    { "type": "drag", "start": "200", "points": [
        {"x": 250, "y": 1700, "hold": 100, "move": 500},
        {"x": 250, "y": 1450, "hold": 400, "move": 500},
        {"x": 400, "y": 1450, "hold": 200, "move": 0}
      ]
    },
    { "type": "call", "start": "1600", "func": "dodge_combo" }
  ]
}
        """.trimIndent()
    }
}
