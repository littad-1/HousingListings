package com.example.housinglistings

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class QuotaMonitorActivity : AppCompatActivity() {

    private lateinit var cacheManager: VideoCacheManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 临时：动态创建界面，完全不依赖布局文件
        createDynamicLayout()

        cacheManager = VideoCacheManager(this)
        loadQuotaInfo()
    }

    private fun createDynamicLayout() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }

        // 标题
        val title = TextView(this).apply {
            text = "阿里云OSS额度监控"
            textSize = 24f
            setPadding(0, 0, 0, 50)
        }
        layout.addView(title)

        // 存储使用情况
        val storageTitle = TextView(this).apply {
            text = "存储使用情况"
            textSize = 18f
            setPadding(0, 20, 0, 10)
        }
        layout.addView(storageTitle)

        val tvStorageUsage = TextView(this).apply {
            text = "存储使用量：--"
            textSize = 16f
            setPadding(0, 0, 0, 20)
        }
        layout.addView(tvStorageUsage)

        // 流量使用情况
        val trafficTitle = TextView(this).apply {
            text = "流量使用情况"
            textSize = 18f
            setPadding(0, 0, 0, 10)
        }
        layout.addView(trafficTitle)

        val tvTrafficRemaining = TextView(this).apply {
            text = "本月剩余流量：--"
            textSize = 16f
            setPadding(0, 0, 0, 30)
        }
        layout.addView(tvTrafficRemaining)

        // 缓存管理
        val cacheTitle = TextView(this).apply {
            text = "本地缓存管理"
            textSize = 18f
            setPadding(0, 0, 0, 10)
        }
        layout.addView(cacheTitle)

        val tvCacheSize = TextView(this).apply {
            text = "缓存大小：--"
            textSize = 16f
        }
        layout.addView(tvCacheSize)

        val tvCacheFileCount = TextView(this).apply {
            text = "缓存文件数：--"
            textSize = 16f
            setPadding(0, 0, 0, 30)
        }
        layout.addView(tvCacheFileCount)

        // 操作按钮
        val btnClearCache = Button(this).apply {
            text = "清理所有缓存"
            setOnClickListener { clearCache() }
            setPadding(0, 0, 0, 20)
        }
        layout.addView(btnClearCache)

        val btnRefresh = Button(this).apply {
            text = "刷新信息"
            setOnClickListener { loadQuotaInfo() }
        }
        layout.addView(btnRefresh)

        setContentView(layout)
    }

    private fun loadQuotaInfo() {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                // 模拟OSS额度信息
                // 缓存信息
                val cacheSize = cacheManager.getCacheSize()
                val cacheFileCount = cacheManager.getCacheFileCount()
                val cacheSizeMB = String.format(Locale.getDefault(), "%.2f", cacheSize / 1024.0 / 1024.0)

                Toast.makeText(this@QuotaMonitorActivity,
                    "额度信息加载完成\n缓存大小: ${cacheSizeMB}MB\n文件数: $cacheFileCount",
                    Toast.LENGTH_LONG).show()

            } catch (e: Exception) {
                Toast.makeText(this@QuotaMonitorActivity, "加载信息失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun clearCache() {
        CoroutineScope(Dispatchers.Main).launch {
            val success = cacheManager.clearAllCache()
            if (success) {
                Toast.makeText(this@QuotaMonitorActivity, "缓存清理成功", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@QuotaMonitorActivity, "缓存清理失败", Toast.LENGTH_SHORT).show()
            }
        }
    }
}