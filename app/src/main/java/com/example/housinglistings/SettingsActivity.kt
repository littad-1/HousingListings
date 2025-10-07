package com.example.housinglistings

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    // 视图变量 - 本地缓存相关
    private lateinit var cacheSizeTextView: TextView
    private lateinit var cacheFileCountTextView: TextView
    private lateinit var clearCacheButton: Button

    // 🔧 新增：OSS额度相关视图
    private lateinit var tvStorageProgress: TextView
    private lateinit var tvStorageUsed: TextView
    private lateinit var tvStorageRemaining: TextView
    private lateinit var tvStoragePercentage: TextView

    private lateinit var tvTrafficProgress: TextView
    private lateinit var tvTrafficUsed: TextView
    private lateinit var tvTrafficRemaining: TextView
    private lateinit var tvTrafficPercentage: TextView

    private lateinit var tvDataStatus: TextView
    private lateinit var tvLastUpdate: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        Log.d("SettingsActivity", "设置页面创建")

        // 初始化视图
        initViews()

        // 设置点击监听器
        setupClickListeners()

        // 加载缓存信息
        loadCacheInfo()
        // 🔧 新增：加载OSS额度信息
        loadOSSQuotaInfo()
    }

    private fun initViews() {
        try {
            // 本地缓存视图
            cacheSizeTextView = findViewById(R.id.tv_cache_size)
            cacheFileCountTextView = findViewById(R.id.tv_cache_file_count)
            clearCacheButton = findViewById(R.id.btn_clear_cache)

            // 🔧 新增：初始化OSS额度视图
            tvStorageProgress = findViewById(R.id.tv_storage_progress)
            tvStorageUsed = findViewById(R.id.tv_storage_used)
            tvStorageRemaining = findViewById(R.id.tv_storage_remaining)
            tvStoragePercentage = findViewById(R.id.tv_storage_percentage)

            tvTrafficProgress = findViewById(R.id.tv_traffic_progress)
            tvTrafficUsed = findViewById(R.id.tv_traffic_used)
            tvTrafficRemaining = findViewById(R.id.tv_traffic_remaining)
            tvTrafficPercentage = findViewById(R.id.tv_traffic_percentage)

            tvDataStatus = findViewById(R.id.tv_data_status)
            tvLastUpdate = findViewById(R.id.tv_last_update)

            Log.d("SettingsActivity", "视图初始化完成")
        } catch (e: Exception) {
            Log.e("SettingsActivity", "视图初始化失败: ${e.message}", e)
            Toast.makeText(this, "页面加载失败", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun setupClickListeners() {
        clearCacheButton.setOnClickListener {
            Log.d("SettingsActivity", "点击清理缓存按钮")
            showClearCacheConfirmation()
        }
    }

    // 🔧 新增：加载OSS额度信息
    private fun loadOSSQuotaInfo() {
        Log.d("SettingsActivity", "开始加载OSS额度信息")

        // 显示加载状态
        setQuotaLoadingState()

        lifecycleScope.launch {
            try {
                Log.d("SettingsActivity", "在协程中加载OSS额度信息")
                val ossService = OSSService(this@SettingsActivity)
                val quotaInfo = ossService.getRealQuotaInfo()

                Log.d("SettingsActivity", "OSS额度信息加载完成: $quotaInfo")

                // 更新UI
                updateQuotaInfoUI(quotaInfo)

            } catch (e: Exception) {
                Log.e("SettingsActivity", "加载OSS额度信息异常: ${e.message}", e)
                runOnUiThread {
                    Toast.makeText(this@SettingsActivity, "加载额度信息失败", Toast.LENGTH_SHORT).show()
                    setQuotaErrorState()
                }
            }
        }
    }

    // 🔧 新增：设置额度加载状态
    private fun setQuotaLoadingState() {
        tvStorageProgress.text = "加载中..."
        tvStorageUsed.text = "加载中..."
        tvStorageRemaining.text = "加载中..."
        tvStoragePercentage.text = "加载中..."

        tvTrafficProgress.text = "加载中..."
        tvTrafficUsed.text = "加载中..."
        tvTrafficRemaining.text = "加载中..."
        tvTrafficPercentage.text = "加载中..."

        tvDataStatus.text = "正在获取阿里云OSS额度信息..."
        tvLastUpdate.text = "更新时间: 加载中..."
    }

    // 🔧 新增：设置额度错误状态
    private fun setQuotaErrorState() {
        tvStorageProgress.text = "加载失败"
        tvStorageUsed.text = "加载失败"
        tvStorageRemaining.text = "加载失败"
        tvStoragePercentage.text = "加载失败"

        tvTrafficProgress.text = "加载失败"
        tvTrafficUsed.text = "加载失败"
        tvTrafficRemaining.text = "加载失败"
        tvTrafficPercentage.text = "加载失败"

        tvDataStatus.text = "数据加载失败，请检查网络连接"
        tvLastUpdate.text = "更新时间: 加载失败"
    }

    // 🔧 新增：更新额度信息UI
    private fun updateQuotaInfoUI(quotaInfo: OSSService.OSSQuotaInfo) {
        runOnUiThread {
            try {
                // 存储额度信息
                tvStorageProgress.text = String.format(
                    Locale.getDefault(),
                    "%.1f/%.1f GB",
                    quotaInfo.usedStorageGB,
                    quotaInfo.totalStorageGB
                )
                tvStorageUsed.text = String.format(Locale.getDefault(), "%.1f GB", quotaInfo.usedStorageGB)
                tvStorageRemaining.text = String.format(Locale.getDefault(), "%.1f GB", quotaInfo.remainingStorageGB)
                tvStoragePercentage.text = String.format(Locale.getDefault(), "%.1f%%", quotaInfo.storageUsagePercentage)

                // 流量额度信息
                tvTrafficProgress.text = String.format(
                    Locale.getDefault(),
                    "%.1f/%.1f GB",
                    quotaInfo.usedTrafficGB,
                    quotaInfo.totalTrafficGB
                )
                tvTrafficUsed.text = String.format(Locale.getDefault(), "%.1f GB", quotaInfo.usedTrafficGB)
                tvTrafficRemaining.text = String.format(Locale.getDefault(), "%.1f GB", quotaInfo.remainingTrafficGB)
                tvTrafficPercentage.text = String.format(Locale.getDefault(), "%.1f%%", quotaInfo.trafficUsagePercentage)

                // 状态信息
                tvDataStatus.text = if (quotaInfo.isMockData) {
                    "⚠️ 当前显示为模拟数据，实际数据需配置阿里云API"
                } else {
                    "✅ 实时OSS额度数据"
                }
                tvLastUpdate.text = "更新时间: ${quotaInfo.lastUpdateTime}"

                Log.d("SettingsActivity", "更新OSS额度UI完成")

            } catch (e: Exception) {
                Log.e("SettingsActivity", "更新额度信息UI失败: ${e.message}", e)
            }
        }
    }

    private fun loadCacheInfo() {
        Log.d("SettingsActivity", "开始加载缓存信息")

        // 显示加载状态
        cacheSizeTextView.text = "计算中..."
        cacheFileCountTextView.text = "计算中..."

        // 使用协程加载缓存信息
        lifecycleScope.launch {
            try {
                Log.d("SettingsActivity", "在协程中加载缓存信息")

                // 创建视频缓存管理器
                val videoCacheManager = VideoCacheManager(this@SettingsActivity)

                // 获取缓存大小和文件数量
                val cacheSize = videoCacheManager.getCacheSize()
                val cacheFileCount = videoCacheManager.getCacheFileCount()

                Log.d("SettingsActivity", "缓存信息加载完成: 大小=$cacheSize, 文件数=$cacheFileCount")

                // 更新UI
                updateCacheInfo(cacheSize, cacheFileCount)

            } catch (e: Exception) {
                Log.e("SettingsActivity", "加载缓存信息异常: ${e.message}", e)
                runOnUiThread {
                    Toast.makeText(this@SettingsActivity, "加载缓存信息失败", Toast.LENGTH_SHORT).show()
                    cacheSizeTextView.text = "加载失败"
                    cacheFileCountTextView.text = "加载失败"
                }
            }
        }
    }

    private fun updateCacheInfo(cacheSize: Long, fileCount: Int) {
        runOnUiThread {
            try {
                // 格式化缓存大小
                val sizeText = formatFileSize(cacheSize)
                cacheSizeTextView.text = sizeText
                // 使用资源字符串避免警告
                cacheFileCountTextView.text = resources.getString(R.string.file_count_format, fileCount)

                Log.d("SettingsActivity", "更新缓存UI: $sizeText, $fileCount 个文件")

                // 如果没有缓存，禁用清理按钮
                if (cacheSize == 0L) {
                    clearCacheButton.isEnabled = false
                    clearCacheButton.text = "暂无缓存可清理"
                    clearCacheButton.alpha = 0.5f
                } else {
                    clearCacheButton.isEnabled = true
                    clearCacheButton.text = "清理所有视频缓存"
                    clearCacheButton.alpha = 1.0f
                }

            } catch (e: Exception) {
                Log.e("SettingsActivity", "更新缓存信息UI失败: ${e.message}", e)
            }
        }
    }

    private fun formatFileSize(size: Long): String {
        return when {
            size == 0L -> "0 B"
            size < 1024 -> String.format(Locale.getDefault(), "%d B", size)
            size < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f KB", size / 1024.0)
            size < 1024 * 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f MB", size / (1024.0 * 1024.0))
            else -> String.format(Locale.getDefault(), "%.1f GB", size / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private fun showClearCacheConfirmation() {
        Log.d("SettingsActivity", "显示清理缓存确认对话框")

        AlertDialog.Builder(this)
            .setTitle("清理视频缓存")
            .setMessage("确定要清理所有本地视频缓存吗？\n\n清理后：\n• 释放手机存储空间\n• 再次播放视频需要重新下载\n• 会消耗流量")
            .setPositiveButton("确定清理") { _, _ ->
                Log.d("SettingsActivity", "用户确认清理缓存")
                clearAllVideoCache()
            }
            .setNegativeButton("取消") { dialog, _ ->
                Log.d("SettingsActivity", "用户取消清理缓存")
                dialog.dismiss()
            }
            .setCancelable(true)
            .show()
    }

    private fun clearAllVideoCache() {
        Log.d("SettingsActivity", "开始清理所有视频缓存")

        // 显示清理中状态
        clearCacheButton.isEnabled = false
        clearCacheButton.text = "清理中..."

        // 使用协程清理缓存
        lifecycleScope.launch {
            try {
                Log.d("SettingsActivity", "在协程中清理缓存")

                val videoCacheManager = VideoCacheManager(this@SettingsActivity)
                val success = videoCacheManager.clearAllCache()

                Log.d("SettingsActivity", "缓存清理完成，结果: $success")

                runOnUiThread {
                    if (success) {
                        Toast.makeText(this@SettingsActivity, "✅ 缓存清理完成", Toast.LENGTH_SHORT).show()
                        Log.d("SettingsActivity", "缓存清理成功")
                    } else {
                        Toast.makeText(this@SettingsActivity, "❌ 缓存清理失败", Toast.LENGTH_SHORT).show()
                        Log.e("SettingsActivity", "缓存清理失败")
                    }

                    // 重新加载缓存信息
                    loadCacheInfo()
                }

            } catch (e: Exception) {
                Log.e("SettingsActivity", "清理缓存异常: ${e.message}", e)
                runOnUiThread {
                    Toast.makeText(this@SettingsActivity, "清理失败: ${e.message}", Toast.LENGTH_LONG).show()
                    // 重新加载缓存信息
                    loadCacheInfo()
                }
            }
        }
    }

    // 刷新按钮功能（可选）
    fun onRefreshClick(view: android.view.View) {
        Log.d("SettingsActivity", "手动刷新数据")
        loadCacheInfo()
        loadOSSQuotaInfo()
        Toast.makeText(this, "正在刷新数据...", Toast.LENGTH_SHORT).show()
    }
}