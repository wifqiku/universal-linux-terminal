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
    private lateinit var status: TextView
    private lateinit var installButton: Button
    private lateinit var cwd: File
    private lateinit var runtime: LinuxRuntime
    private val executor = Executors.newSingleThreadExecutor()
    private val history = mutableListOf<String>()
    private var historyIndex = 0
    @Volatile private var runningProcess: Process? = null
    @Volatile private var isRunning = false
    private var linuxCwd = "/root"

    private val green = Color.rgb(100, 230, 150)
    private val background = Color.rgb(13, 17, 20)
    private val muted = Color.rgb(160, 175, 168)
    private val red = Color.rgb(255, 130, 120)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cwd = filesDir
        runtime = LinuxRuntime(this)
        window.statusBarColor = background
        window.navigationBarColor = background
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildUi()
        printLine("UNIVERSAL LINUX TERMINAL", green)
        printLine("Android ARM64 • tanpa root")
        printLine("Runtime Linux: ${if (runtime.isInstalled()) "Debian 12 Bookworm terpasang" else "Debian belum dipasang"}")
        printLine("Tekan INSTALL LINUX untuk mengunduh PRoot dan root filesystem.")
        printLine("Runtime: Debian 12 Bookworm ARM64 • manajer paket APT.")
        printLine("Ketik help untuk bantuan.")
        updateStatus()
        printPrompt()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(this@MainActivity.background)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply {
            text = "UNIVERSAL LINUX"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(green)
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(Button(this).apply { text = "CLEAR"; setOnClickListener { output.text = ""; printPrompt() } })
        root.addView(header)

        status = TextView(this).apply {
            textSize = 11f
            setTextColor(muted)
            setPadding(dp(4), dp(3), dp(4), dp(7))
        }
        root.addView(status)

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
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        installButton = Button(this).apply {
            text = if (runtime.isInstalled()) "LINUX TERPASANG" else "INSTALL DEBIAN 12 (PRoot + APT)"
            isEnabled = !runtime.isInstalled()
            setOnClickListener { installLinux() }
        }
        root.addView(installButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)))

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "Ketik perintah Linux…"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 14f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEND
            setBackgroundColor(Color.rgb(31, 38, 42))
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) { submitCommand(); true } else false
            }
        }
        controls.addView(input, LinearLayout.LayoutParams(0, dp(50), 1f))
        controls.addView(Button(this).apply { text = "RUN"; setOnClickListener { submitCommand() } })
        controls.addView(Button(this).apply { text = "STOP"; setOnClickListener { stopCommand() } })
        root.addView(controls)
        setContentView(root)
    }

    private fun installLinux() {
        if (isRunning) return
        isRunning = true
        installButton.isEnabled = false
        input.isEnabled = false
        append("\nMemulai instalasi Linux…\n", green)
        executor.execute {
            try {
                runtime.install { message -> runOnUiThread { printLine(message, muted) } }
                runOnUiThread {
                    printLine("Instalasi selesai. Menjalankan pemeriksaan…", green)
                    updateStatus()
                    installButton.text = "LINUX TERPASANG"
                    installButton.isEnabled = false
                    printPrompt()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    printLine("Instalasi gagal: ${e.message}", red)
                    installButton.text = "COBA INSTALL LAGI"
                    installButton.isEnabled = true
                }
            } finally {
                isRunning = false
                runOnUiThread { input.isEnabled = true }
            }
        }
    }

    private fun submitCommand() {
        val command = input.text.toString().trim()
        if (command.isEmpty() || isRunning) return
        input.setText("")
        history.add(command); historyIndex = history.size
        append("\n", Color.WHITE)
        when {
            command == "clear" -> { output.text = ""; printPrompt(); return }
            command == "help" -> {
                printLine("Perintah: help, clear, pwd, cd, exit")
                printLine("Setelah instalasi: apt update; apt install git python3 python3-pip nodejs npm bash curl wget nano")
                printLine("Contoh: git --version | python3 --version | apt install build-essential")
                printLine("Perintah berjalan di lingkungan Linux terpisah, bukan Android host.")
                printPrompt(); return
            }
            command == "exit" -> { printLine("Sesi perintah selesai."); printPrompt(); return }
            command.startsWith("cd") && (command.length == 2 || command[2].isWhitespace()) -> {
                val arg = command.removePrefix("cd").trim().ifBlank { "/root" }
                val target = if (arg.startsWith("/")) arg else if (arg == "~") "/root" else "$linuxCwd/$arg"
                val safe = shellQuote(target)
                if (runtime.isInstalled()) runLinux("if [ -d $safe ]; then cd $safe && pwd; else echo 'cd: folder tidak ditemukan'; exit 2; fi", true)
                else {
                    val f = if (arg.startsWith("/")) File(arg) else File(cwd, arg)
                    if (f.isDirectory) cwd = f.canonicalFile else printLine("cd: folder tidak ditemukan", red)
                    printPrompt()
                }
                return
            }
            command == "pwd" && runtime.isInstalled() -> { printLine(linuxCwd); printPrompt(); return }
        }
        if (runtime.isInstalled()) {
            val cmd = "cd ${shellQuote(linuxCwd)} 2>/dev/null || cd /root; $command"
            runLinux(cmd, false)
        } else runAndroidShell(command)
    }

    private fun runLinux(command: String, updateCwd: Boolean) {
        isRunning = true; input.isEnabled = false
        append("${linuxCwd} # $command\n", green)
        executor.execute {
            try {
                val code = runtime.run(command) { line -> runOnUiThread { printLine(line) } }
                if (updateCwd && code == 0) {
                    val result = runtime.run("pwd") { line -> linuxCwd = line.trim().ifBlank { linuxCwd } }
                }
                if (code != 0) runOnUiThread { printLine("[exit code: $code]", muted) }
            } catch (e: Exception) { runOnUiThread { printLine("Linux error: ${e.message}", red) } }
            finally {
                isRunning = false
                runOnUiThread { input.isEnabled = true; printPrompt() }
            }
        }
    }

    private fun runAndroidShell(command: String) {
        isRunning = true; input.isEnabled = false
        append("${cwd.absolutePath} $ $command\n", green)
        executor.execute {
            try {
                val process = ProcessBuilder("/system/bin/sh", "-c", command).directory(cwd).redirectErrorStream(true).start()
                runningProcess = process
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) runOnUiThread { printLine(line ?: "") }
                }
                if (!process.waitFor(120, TimeUnit.SECONDS)) process.destroyForcibly()
                else if (process.exitValue() != 0) runOnUiThread { printLine("[exit code: ${process.exitValue()}]", muted) }
            } catch (e: Exception) { runOnUiThread { printLine("Gagal: ${e.message}", red) } }
            finally {
                runningProcess = null; isRunning = false
                runOnUiThread { input.isEnabled = true; printPrompt() }
            }
        }
    }

    private fun stopCommand() {
        runtime.stop()
        runningProcess?.destroyForcibly()
        if (runtime.isInstalled()) runtime.cancelled = false
        printLine("^C", Color.rgb(255, 190, 90))
    }

    private fun updateStatus() {
        status.text = if (runtime.isInstalled()) "● Debian 12 Bookworm ARM64 • APT • PRoot • tanpa root" else "○ Linux belum terpasang • Android shell saja"
        status.setTextColor(if (runtime.isInstalled()) green else muted)
    }

    private fun printPrompt() {
        append(if (runtime.isInstalled()) "$linuxCwd # " else "${cwd.absolutePath} $ ", green)
    }
    private fun shellQuote(s: String) = "'" + s.replace("'", "'\\''") + "'"
    private fun printLine(value: String, color: Int = Color.rgb(220, 226, 222)) = append(value + "\n", color)
    private fun append(value: String, color: Int) {
        val styled = android.text.SpannableString(value).apply {
            setSpan(android.text.style.ForegroundColorSpan(color), 0, length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        output.append(styled)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        runtime.stop()
        runningProcess?.destroyForcibly()
        executor.shutdownNow()
        super.onDestroy()
    }
}
