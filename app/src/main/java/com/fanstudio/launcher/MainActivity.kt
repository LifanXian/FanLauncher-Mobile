package com.fanstudio.launcher

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback ?: return@registerForActivityResult
        filePathCallback = null
        val uris = if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { arrayOf(it) }
                ?: result.data?.clipData?.let { clip ->
                    Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                }
        } else null
        callback.onReceiveValue(uris)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#0B0D14")
        window.navigationBarColor = Color.parseColor("#0B0D14")

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0D14"))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = true
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                useWideViewPort = false
                loadWithOverviewMode = false
                builtInZoomControls = false
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
            }

            addJavascriptInterface(AndroidBridge(), "AndroidBridge")

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    view: WebView?,
                    callback: ValueCallback<Array<Uri>>?,
                    params: FileChooserParams?
                ): Boolean {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = callback
                    return try {
                        val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            type = "image/*"
                            addCategory(Intent.CATEGORY_OPENABLE)
                        }
                        fileChooserLauncher.launch(intent)
                        true
                    } catch (e: Exception) {
                        filePathCallback = null
                        false
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (url.startsWith("file://")) return false
                    return try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
            }
        }

        setContentView(webView)
        webView.loadUrl("file:///android_asset/www/src/renderer/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun showToast(message: String) {
            runOnUiThread {
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
            }
        }

        @JavascriptInterface
        fun openExternal(url: String) {
            runOnUiThread {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun getPlatform(): String = "android"

        @JavascriptInterface
        fun querySampServer(ip: String, port: Int) {
            thread {
                val result = JSONObject().apply {
                    put("addr", "$ip:$port")
                    put("online", false)
                    put("ping", -1)
                    put("players", 0)
                    put("maxPlayers", 0)
                }
                var socket: DatagramSocket? = null
                try {
                    val address = InetAddress.getByName(ip)
                    val ipParts = address.address
                    val packetData = ByteArray(11)
                    packetData[0] = 'S'.code.toByte()
                    packetData[1] = 'A'.code.toByte()
                    packetData[2] = 'M'.code.toByte()
                    packetData[3] = 'P'.code.toByte()
                    packetData[4] = ipParts[0]
                    packetData[5] = ipParts[1]
                    packetData[6] = ipParts[2]
                    packetData[7] = ipParts[3]
                    packetData[8] = (port and 0xFF).toByte()
                    packetData[9] = ((port shr 8) and 0xFF).toByte()
                    packetData[10] = 'i'.code.toByte()

                    socket = DatagramSocket().apply { soTimeout = 2500 }
                    val start = System.currentTimeMillis()
                    socket.send(DatagramPacket(packetData, packetData.size, address, port))

                    val recvBuf = ByteArray(1024)
                    val recvPacket = DatagramPacket(recvBuf, recvBuf.size)
                    socket.receive(recvPacket)
                    val ping = (System.currentTimeMillis() - start).toInt()

                    if (recvPacket.length >= 16) {
                        val bb = ByteBuffer.wrap(recvBuf, 11, recvPacket.length - 11).order(ByteOrder.LITTLE_ENDIAN)
                        bb.get() // password flag
                        val players = bb.short.toInt() and 0xFFFF
                        val maxPlayers = bb.short.toInt() and 0xFFFF
                        result.put("online", true)
                        result.put("ping", ping)
                        result.put("players", players)
                        result.put("maxPlayers", maxPlayers)
                    }
                } catch (_: Exception) {
                    // Biarkan online = false
                } finally {
                    socket?.close()
                }
                val json = result.toString()
                runOnUiThread {
                    webView.evaluateJavascript("window.onSampQueryResult && window.onSampQueryResult($json);", null)
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}