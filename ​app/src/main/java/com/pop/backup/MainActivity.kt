package com.pop.backup

import android.app.Activity
import android.content.*
import android.net.Uri
import android.os.Bundle
import android.webkit.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
        }
        webView.addJavascriptInterface(AppBridge(this), "Android")
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                wv: WebView?, cb: ValueCallback<Array<Uri>>?, params: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = cb
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
                startActivityForResult(Intent.createChooser(intent, "파일 선택"), 1001)
                return true
            }
        }
        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onResume() {
        super.onResume()
        webView.evaluateJavascript("if(window.reloadFromNative) reloadFromNative();", null)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 1001) {
            val result = if (resultCode == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null
            fileCallback?.onReceiveValue(result)
            fileCallback = null
        }
    }
}

class AppBridge(private val ctx: Context) {
    private fun dataFile() = File(ctx.filesDir, "pop_data.json")

    @JavascriptInterface
    fun loadData(): String {
        val f = dataFile()
        return if (f.exists()) f.readText() else ""
    }

    @JavascriptInterface
    fun saveData(json: String) {
        dataFile().writeText(json)
    }
}

class MacroReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.pop.backup.NEW_MSG") return
        val text = intent.getStringExtra("text")?.trim() ?: return
        if (text.isEmpty()) return

        val file = File(context.filesDir, "pop_data.json")
        val state = if (file.exists()) {
            try { JSONObject(file.readText()) } catch (e: Exception) { JSONObject() }
        } else JSONObject()

        if (!state.has("name")) state.put("name", intent.getStringExtra("sender") ?: "아티스트")
        if (!state.has("sub")) state.put("sub", "함께한지 1일")
        val msgs = state.optJSONArray("msgs") ?: JSONArray()

        val now = Date()
        val msg = JSONObject().apply {
            put("id", System.currentTimeMillis())
            put("s", "a")
            put("d", SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now))
            put("t", SimpleDateFormat("HH:mm", Locale.getDefault()).format(now))
            put("type", "txt")
            put("val", text)
        }
        msgs.put(msg)
        state.put("msgs", msgs)
        file.writeText(state.toString())
    }
}
