package com.fanstudio.launcher

import android.graphics.Color
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val newsUrl = "https://raw.githubusercontent.com/LifanXian/FanLauncher/main/data/news.json"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0D14"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 60)
        }

        val header = TextView(this).apply {
            text = "FanLauncher Mobile"
            textSize = 24f
            setTextColor(Color.WHITE)
        }

        val status = TextView(this).apply {
            text = "Memuat berita dari GitHub..."
            textSize = 14f
            setTextColor(Color.parseColor("#9BA3B4"))
            setPadding(0, 16, 0, 24)
        }

        container.addView(header)
        container.addView(status)
        scroll.addView(container)
        setContentView(scroll)

        loadNews(status, container)
    }

    private fun loadNews(status: TextView, container: LinearLayout) {
        thread {
            try {
                val client = OkHttpClient()
                val req = Request.Builder().url(newsUrl).build()
                val body = client.newCall(req).execute().body?.string() ?: "{}"
                val items = JSONObject(body).optJSONArray("items")

                runOnUiThread {
                    if (items == null || items.length() == 0) {
                        status.text = "Belum ada berita."
                        return@runOnUiThread
                    }
                    status.text = "Berhasil memuat ${items.length()} berita"

                    for (i in 0 until items.length()) {
                        val obj = items.getJSONObject(i)
                        val title = TextView(this).apply {
                            text = "• ${obj.optString("title")}"
                            textSize = 16f
                            setTextColor(Color.parseColor("#FF4D6D"))
                            setPadding(0, 24, 0, 6)
                        }
                        val summary = TextView(this).apply {
                            text = obj.optString("summary")
                            textSize = 13f
                            setTextColor(Color.parseColor("#D6DAE5"))
                        }
                        container.addView(title)
                        container.addView(summary)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Gagal memuat berita: ${e.message}"
                }
            }
        }
    }
}