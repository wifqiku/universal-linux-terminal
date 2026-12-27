package id.universallinux.terminal

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var output: TextView
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(15, 18, 20)
        window.navigationBarColor = Color.rgb(15, 18, 20)
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 18, 20))
            setPadding(14, 14, 14, 10)
        }
        root.addView(TextView(this).apply {
            text = "UNIVERSAL LINUX TERMINAL  •  ARM64"
            textSize = 14f
            setTextColor(Color.rgb(95, 220, 145))
            setPadding(4, 8, 4, 14)
        })
        val scroll = ScrollView(this)
        output = TextView(this).apply {
            textSize = 13f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.rgb(220, 225, 220))
            setTextIsSelectable(true)
            text = "Universal Linux Terminal\nTarget: Android ARM64 (no root)\n\n" +
                "Project setup is in progress.\n" +
                "The Debian/PRoot runtime is not installed in this preview build yet.\n\n" +
                "This is an early scaffold, not a working Linux shell yet.\n"
        }
        scroll.addView(output)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        input = EditText(this).apply {
            hint = "Terminal command"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 14f
            singleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            setBackgroundColor(Color.rgb(31, 36, 39))
            setPadding(12, 8, 12, 8)
            isEnabled = false
        }
        row.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Button(this).apply { text = "Run"; isEnabled = false })
        root.addView(row)
        setContentView(root)
    }
}
