package id.universallinux.terminal

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var output: TextView
    private lateinit var input: EditText
    private lateinit var scroll: ScrollView
    private lateinit var cwd: File
    private val executor = Executors.newSingleThreadExecutor()
    private val history = mutableListOf<String>()
    private var historyIndex = 0
    @Volatile private var runningProcess: Process? = null
    @Volatile private var isRunning = false

    private val green = Color.rgb(100, 230, 150)
    private val background = Color.rgb(13, 17, 20)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cwd = filesDir
        window.statusBarColor = background
        window.navigationBarColor = background
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildUi()
        printLine("Universal Linux Terminal", green)
        printLine("Mode awal: Android shell (tanpa root)", green)
        printLine("Folder kerja: ${cwd.absolutePath}")
        printLine("")
        printLine("Catatan: runtime Debian + PRoot belum terpasang pada versi ini.")
        printLine("Ketik 'help' untuk melihat perintah yang tersedia.")
        printPrompt()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(background)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "UNIVERSAL LINUX TERMINAL"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(green)
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(Button(this).apply {
            text = "CLEAR"
            setOnClickListener { output.text = ""; printPrompt() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)))
        root.addView(header)

        scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.rgb(8, 11, 13))
        }
        output = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(220, 226, 222))
            setTextIsSelectable(true)
            setPadding(dp(8), dp(8), dp(8), dp(12))
            gravity = Gravity.TOP or Gravity.START
        }
        scroll.addView(output)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        input = EditText(this).apply {
            hint = "Ketik perintah..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 14f
            singleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            setBackgroundColor(Color.rgb(31, 38, 42))
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                    submitCommand()
                    true
                } else false
            }
        }
        controls.addView(input, LinearLayout.LayoutParams(0, dp(50), 1f))
        controls.addView(Button(this).apply {
            text = "RUN"
            setOnClickListener { submitCommand() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(50)))
        controls.addView(Button(this).apply {
            text = "STOP"
            setOnClickListener { stopCommand() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(50)))
        root.addView(controls)
        setContentView(root)
    }

    private fun submitCommand() {
        val command = input.text.toString().trim()
        if (command.isEmpty() || isRunning) return
        input.setText("")
        history.add(command)
        historyIndex = history.size
        append("\n", Color.WHITE)
        append("${cwd.absolutePath} $command\n", green)
        when {
            command == "clear" -> {
                output.text = ""
                printPrompt()
            }
            command == "help" -> {
                printLine("Perintah bawaan: help, pwd, cd, clear, exit")
                printLine("Perintah lain dijalankan melalui /system/bin/sh Android.")
                printLine("Contoh: ls, cat, mkdir, cp, mv, rm, find, grep, git (jika tersedia).")
                printLine("Debian/PRoot dan APT belum tersedia pada tahap ini.")
                printPrompt()
            }
            command == "pwd" -> {
                printLine(cwd.absolutePath)
                printPrompt()
            }
            command == "exit" -> {
                printLine("Sesi shell tetap terbuka. Gunakan tombol kembali untuk keluar dari aplikasi.")
                printPrompt()
            }
            command.startsWith("cd") && (command.length == 2 || command[2].isWhitespace()) -> {
                changeDirectory(command.removePrefix("cd").trim())
                printPrompt()
            }
            else -> runShellCommand(command)
        }
    }

    private fun changeDirectory(argument: String) {
        val target = when {
            argument.isBlank() || argument == "~" -> filesDir
            argument.startsWith("/") -> File(argument)
            argument.startsWith("~/") -> File(filesDir, argument.substring(2))
            else -> File(cwd, argument)
        }.canonicalFile
        if (target.isDirectory) cwd = target else printLine("cd: folder tidak ditemukan: $argument", Color.rgb(255, 130, 120))
    }

    private fun runShellCommand(command: String) {
        isRunning = true
        setControlsEnabled(false)
        executor.execute {
            try {
                val process = ProcessBuilder("/system/bin/sh", "-c", command)
                    .directory(cwd)
                    .redirectErrorStream(true)
                    .apply {
                        environment()["HOME"] = filesDir.absolutePath
                        environment()["PWD"] = cwd.absolutePath
                    }
                    .start()
                runningProcess = process
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val text = line ?: continue
                        runOnUiThread { printLine(text) }
                    }
                }
                val finished = process.waitFor(120, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    runOnUiThread { printLine("Perintah dihentikan: batas waktu 120 detik.", Color.rgb(255, 190, 90)) }
                } else if (process.exitValue() != 0) {
                    runOnUiThread { printLine("[exit code: ${process.exitValue()}]", Color.rgb(255, 190, 90)) }
                }
            } catch (e: Exception) {
                runOnUiThread { printLine("Gagal menjalankan perintah: ${e.message}", Color.rgb(255, 130, 120)) }
            } finally {
                runningProcess = null
                isRunning = false
                runOnUiThread {
                    setControlsEnabled(true)
                    printPrompt()
                }
            }
        }
    }

    private fun stopCommand() {
        runningProcess?.destroyForcibly()
        printLine("^C", Color.rgb(255, 190, 90))
    }

    private fun setControlsEnabled(enabled: Boolean) {
        input.isEnabled = enabled
    }

    private fun printPrompt() {
        append("${cwd.absolutePath} $ ", green)
    }

    private fun printLine(value: String, color: Int = Color.rgb(220, 226, 222)) {
        append(value + "\n", color)
    }

    private fun append(value: String, color: Int) {
        val start = output.text.length
        output.append(value)
        output.text.setSpan(
            android.text.style.ForegroundColorSpan(color),
            start,
            output.text.length,
            android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        runningProcess?.destroyForcibly()
        executor.shutdownNow()
        super.onDestroy()
    }
}
