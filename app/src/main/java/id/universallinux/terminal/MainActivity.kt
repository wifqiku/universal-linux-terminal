package id.universallinux.terminal

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.view.inputmethod.EditorInfo
import android.text.InputType
import android.widget.LinearLayout
import android.widget.TextView
import android.view.ViewGroup
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private lateinit var terminal: WebView
    private lateinit var status: TextView
    private lateinit var installButton: Button
    private lateinit var commandInput: EditText
    private lateinit var runtime: LinuxRuntime
    private val worker = Executors.newCachedThreadPool()
    private val nativePty by lazy { NativePty() }
    @Volatile private var masterFd = -1
    @Volatile private var childPid = -1
    @Volatile private var starting = false
    private val reading = AtomicBoolean(false)
    private val bg = Color.rgb(13,17,20)
    private val green = Color.rgb(100,230,150)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runtime = LinuxRuntime(this)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        // Android 15 enforces edge-to-edge for targetSdk 35 unless decor fitting is restored.
        // Keep the activity content inside system bars so ADJUST_RESIZE can lift the key row
        // above the on-screen keyboard instead of leaving it behind the IME.
        if (android.os.Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(true)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildUi()
        refreshStatus()
        terminal.loadUrl("file:///android_asset/terminal/index.html")
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(6),dp(4),dp(6),dp(4))
        }
        val bar = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL }
        status = TextView(this).apply { setTextColor(green); textSize=11f }
        bar.addView(status,LinearLayout.LayoutParams(0,dp(38),1f))
        installButton = Button(this).apply {
            text=if(runtime.isInstalled()) "DEBIAN OK" else "INSTALL DEBIAN"
            setOnClickListener { installLinux() }
        }
        bar.addView(installButton)
        bar.addView(Button(this).apply { text="RESTART"; setOnClickListener { stopPty(); startPty(24,80) } })
        root.addView(bar)
        terminal = WebView(this).apply {
            setBackgroundColor(Color.rgb(8,11,13))
            settings.javaScriptEnabled=true
            settings.domStorageEnabled=false
            settings.allowFileAccess=true
            settings.allowContentAccess=false
            isFocusable=true
            isFocusableInTouchMode=true
            setOnTouchListener { v, _ -> v.requestFocus(); false }
            webChromeClient=WebChromeClient()
            webViewClient=WebViewClient()
            addJavascriptInterface(TerminalBridge(),"Android")
        }
        root.addView(terminal,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1f))
        // Native Android input fallback: reliable keyboard entry even when WebView IME focus fails.
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        commandInput = EditText(this).apply {
            hint = "Ketik perintah Linux di sini…"
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            textSize = 14f
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(10), 0, dp(10), 0)
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_SEND ||
                    (event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER &&
                     event.action == android.view.KeyEvent.ACTION_DOWN)) {
                    sendCommandInput()
                    true
                } else false
            }
        }
        inputRow.addView(commandInput, LinearLayout.LayoutParams(0, dp(48), 1f))
        inputRow.addView(Button(this).apply {
            text = "KIRIM"
            setOnClickListener { sendCommandInput() }
        })
        root.addView(inputRow)
        terminal.isFocusableInTouchMode = true
        val keys = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL }
        fun key(label:String, payload:String) {
            keys.addView(Button(this@MainActivity).apply {
                text=label
                isAllCaps=false
                textSize=10f
                setPadding(dp(4),0,dp(4),0)
                minWidth=dp(42)
                setOnClickListener { terminal.evaluateJavascript("Android.sendInput('$payload')",null) }
            },LinearLayout.LayoutParams(0,dp(38),1f))
        }
        key("CTRL+C","Aw=="); key("CTRL+D","BA=="); key("TAB","CQ=="); key("ESC","Gw==")
        key("↑","G1tB"); key("↓","G1tC")
        root.addView(keys)
        root.isFocusableInTouchMode = true
        setContentView(root)
    }

    private fun installLinux() {
        if(starting || masterFd>=0) return
        installButton.isEnabled=false
        status.text="Menginstal Debian…"
        worker.execute {
            try {
                runtime.install { msg -> runOnUiThread { status.text=msg } }
                runOnUiThread {
                    refreshStatus()
                    installButton.text="DEBIAN OK"
                    installButton.isEnabled=true
                    terminal.evaluateJavascript("window.startLinuxShell && window.startLinuxShell()", null)
                }
            } catch(e:Exception) {
                runOnUiThread {
                    status.text="Instalasi Debian gagal"
                    installButton.isEnabled=true
                    android.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle("Instalasi Debian gagal")
                        .setMessage(e.message ?: e.javaClass.simpleName)
                        .setPositiveButton("Tutup", null)
                        .setNeutralButton("Coba lagi") { _, _ -> installLinux() }
                        .show()
                }
            }
        }
    }

    private fun refreshStatus() {
        val ready=runtime.isInstalled()
        status.text=if(ready) "● Debian 12 • ARM64 • PTY" else "○ Debian belum dipasang"
        installButton.text=if(ready) "DEBIAN OK" else "INSTALL DEBIAN"
        installButton.isEnabled=!ready
    }

    inner class TerminalBridge {
        @JavascriptInterface fun start() { startPty(24,80) }
        @JavascriptInterface fun sendInput(encoded:String) {
            val fd=masterFd
            if(fd<0) return
            try {
                val bytes=Base64.decode(encoded,Base64.DEFAULT)
                nativePty.write(fd,bytes,bytes.size)
            } catch(_:Exception) {}
        }
        @JavascriptInterface fun resize(rows:Int,cols:Int) {
            val fd=masterFd
            if(fd>=0) try { nativePty.resize(fd,rows.coerceIn(2,300),cols.coerceIn(2,500)) } catch(_:Exception) {}
        }
    }

    @Synchronized private fun startPty(rows:Int,cols:Int) {
        if(starting || masterFd>=0) return
        if(!runtime.isInstalled()) {
            runOnUiThread { status.text="Pasang Debian terlebih dahulu." }
            return
        }
        starting=true
        worker.execute {
            try {
                val pair=nativePty.spawn(runtime.interactiveCommand(),runtime.interactiveEnvironment(),
                    runtime.rootfs.resolve("root").absolutePath,intArrayOf(rows,cols))
                    ?: error("PTY gagal dibuat")
                masterFd=pair[0]; childPid=pair[1]
                reading.set(true)
                runOnUiThread { status.text="● Debian 12 • sesi shell aktif" }
                val buffer=ByteArray(8192)
                while(reading.get()) {
                    val n=nativePty.read(masterFd,buffer)
                    if(n<=0) break
                    val b64=Base64.encodeToString(buffer,0,n,Base64.NO_WRAP)
                    runOnUiThread {
                        if (!isFinishing) terminal.evaluateJavascript("window.termWrite && window.termWrite('$b64')", null)
                    }
                }
            } catch(e:Exception) {
                runOnUiThread { status.text="PTY: ${e.message}" }
            } finally {
                reading.set(false)
                val fd=masterFd; val pid=childPid
                masterFd=-1; childPid=-1
                try { nativePty.closeSession(fd,pid) } catch(_:Exception) {}
                runOnUiThread { if(!isFinishing) status.text="Sesi terminal berhenti" }
                starting=false
            }
        }
    }

    private fun sendCommandInput() {
        val text = commandInput.text?.toString().orEmpty()
        if (text.isEmpty()) return
        val fd = masterFd
        if (fd < 0) {
            status.text = "Shell belum aktif. Tekan RESTART."
            return
        }
        try {
            val bytes = (text + "\\n").toByteArray(Charsets.UTF_8)
            nativePty.write(fd, bytes, bytes.size)
            commandInput.text?.clear()
        } catch (e: Exception) {
            status.text = "Input gagal: ${e.message}"
        }
    }

    private fun stopPty() {
        reading.set(false)
        val fd=masterFd; val pid=childPid
        masterFd=-1; childPid=-1
        if(fd>=0) try { nativePty.closeSession(fd,pid) } catch(_:Exception) {}
    }

    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
    override fun onDestroy() {
        stopPty()
        worker.shutdownNow()
        terminal.removeJavascriptInterface("Android")
        terminal.destroy()
        super.onDestroy()
    }
}
