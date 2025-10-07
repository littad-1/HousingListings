package com.example.housinglistings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.util.Log
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import java.io.File
import java.io.FileOutputStream
import java.io.Serializable
import java.util.ArrayList
import android.Manifest
import android.content.pm.PackageManager
import android.os.Environment
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 🎬 更新：使用新的ExoPlayer导入
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.ui.StyledPlayerView
import com.google.android.exoplayer2.source.ProgressiveMediaSource
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource
import com.google.android.exoplayer2.DefaultLoadControl
import com.google.android.exoplayer2.DefaultRenderersFactory
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector

class HousingDetailActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var layoutIndicator: LinearLayout
    private lateinit var titleTextView: TextView
    private lateinit var priceTextView: TextView
    private lateinit var priceUnitTextView: TextView
    private lateinit var phoneTextView: TextView
    private lateinit var descriptionTextView: TextView
    private lateinit var floorTextView: TextView
    private lateinit var areaTextView: TextView
    private lateinit var deleteButton: Button
    private lateinit var callButton: Button
    private lateinit var shareButton: Button
    private lateinit var editButton: Button
    private lateinit var downloadButton: Button

    // 新增视图变量
    private lateinit var buildingNumberTextView: TextView
    private lateinit var propertyTypeTextView: TextView
    private lateinit var createdDateTextView: TextView
    private lateinit var lastModifiedDateTextView: TextView

    // 🎬 新增视频相关视图变量
    private lateinit var videoSection: LinearLayout
    private lateinit var videoPlayerContainer: FrameLayout
    private lateinit var videoPlaceholder: TextView
    private lateinit var videoThumbnail: ImageView
    private lateinit var playVideoButton: ImageButton
    private lateinit var videoTitle: TextView
    private lateinit var videoDescription: TextView
    private lateinit var shareVideoButton: Button
    private lateinit var downloadVideoButton: Button
    private lateinit var deleteLocalVideoButton: Button
    private lateinit var fullscreenButton: Button

    // 🎬 ExoPlayer变量
    private var exoPlayer: ExoPlayer? = null
    private var isVideoPlaying = false
    private var currentVideoUrl: String = ""

    // 🎬 新增：视频缓存管理器
    private lateinit var videoCacheManager: VideoCacheManager

    // 🔧 修复：将 currentHousing 改为可空类型并正确初始化
    private var currentHousing: Housing? = null

    // 存储权限请求码
    private companion object {
        const val STORAGE_PERMISSION_REQUEST_CODE = 1001
        const val VIDEO_STORAGE_PERMISSION_REQUEST_CODE = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_housing_detail)

        Log.d("HousingDetail", "详情页创建")
        try {
            initViews()
            // 🎬 初始化视频缓存管理器
            videoCacheManager = VideoCacheManager(this)
            getHousingData()
            setupClickListeners()
            Log.d("HousingDetail", "详情页初始化完成")
        } catch (e: Exception) {
            Log.e("HousingDetail", "详情页初始化失败: ${e.message}", e)
            Toast.makeText(this, "页面加载失败", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun initViews() {
        viewPager = findViewById(R.id.viewPager)
        layoutIndicator = findViewById(R.id.layout_indicator)
        titleTextView = findViewById(R.id.detail_title)
        priceTextView = findViewById(R.id.detail_price)
        priceUnitTextView = findViewById(R.id.detail_price_unit)
        phoneTextView = findViewById(R.id.detail_phone)
        descriptionTextView = findViewById(R.id.detail_description)
        deleteButton = findViewById(R.id.button_delete)
        callButton = findViewById(R.id.button_call)
        shareButton = findViewById(R.id.button_share)
        editButton = findViewById(R.id.button_edit)
        floorTextView = findViewById(R.id.detail_floor)
        areaTextView = findViewById(R.id.detail_area)

        // 初始化新增的视图
        buildingNumberTextView = findViewById(R.id.detail_building_number)
        propertyTypeTextView = findViewById(R.id.detail_property_type)
        createdDateTextView = findViewById(R.id.detail_created_date)
        lastModifiedDateTextView = findViewById(R.id.detail_last_modified_date)

        // 初始化下载按钮
        downloadButton = findViewById(R.id.button_download)

        // 🎬 初始化视频相关视图
        videoSection = findViewById(R.id.video_section)
        videoPlayerContainer = findViewById(R.id.video_player_container)
        videoPlaceholder = findViewById(R.id.video_placeholder)
        videoThumbnail = findViewById(R.id.video_thumbnail)
        playVideoButton = findViewById(R.id.button_play_video)
        videoTitle = findViewById(R.id.video_title)
        videoDescription = findViewById(R.id.video_description)
        shareVideoButton = findViewById(R.id.button_share_video)
        downloadVideoButton = findViewById(R.id.button_download_video)
        deleteLocalVideoButton = findViewById(R.id.button_delete_local_video)
        fullscreenButton = findViewById(R.id.button_fullscreen)
    }

    private fun getHousingData() {
        @Suppress("DEPRECATION")
        currentHousing = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("HOUSING_ITEM", Housing::class.java)
        } else {
            intent.getSerializableExtra("HOUSING_ITEM") as Housing?
        }
        if (currentHousing == null) {
            Toast.makeText(this, "房源信息加载失败", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        displayHousingData()
    }

    private fun displayHousingData() {
        currentHousing?.let { housing ->
            titleTextView.text = housing.address
            priceTextView.text = housing.price
            priceUnitTextView.text = housing.priceUnit
            phoneTextView.text = "联系电话：${housing.phone}"
            descriptionTextView.text = housing.description
            floorTextView.text = "楼层：${housing.floor}"
            areaTextView.text = "面积：${housing.area}㎡"

            // 新增字段显示
            buildingNumberTextView.text = "楼栋号：${housing.buildingNumber}"

            // 房源类型显示
            val propertyTypeDisplay = housing.getPropertyTypeDisplay()
            if (propertyTypeDisplay.isNotEmpty()) {
                propertyTypeTextView.text = propertyTypeDisplay
                propertyTypeTextView.visibility = View.VISIBLE
            } else {
                propertyTypeTextView.visibility = View.GONE
            }

            // 时间信息显示
            createdDateTextView.text = "录入时间：${housing.createdDate}"
            lastModifiedDateTextView.text = "上次修改：${housing.lastModifiedDate}"

            setupImagePager(housing.imageUris)

            // 🎬 设置视频区域
            setupVideoSection(housing)

            // 如果没有图片，禁用下载按钮
            downloadButton.isEnabled = housing.imageUris.isNotEmpty()

            // 🟢 新增调试日志：检查视频信息
            Log.d("HousingDetail", "=== 房源详情调试信息 ===")
            Log.d("HousingDetail", "房源ID: ${housing.id}")
            Log.d("HousingDetail", "hasVideo(): ${housing.hasVideo()}")
            Log.d("HousingDetail", "videoUrl: ${housing.videoUrl}")
            Log.d("HousingDetail", "videoDescription: ${housing.videoDescription}")
            Log.d("HousingDetail", "videoThumbnail: ${housing.videoThumbnail}")
            Log.d("HousingDetail", "=== 调试信息结束 ===")
        }
    }

    // 🎬 修改：设置视频区域，添加下载状态显示
    private fun setupVideoSection(housing: Housing) {
        Log.d("HousingDetail", "setupVideoSection调用 - hasVideo: ${housing.hasVideo()}")

        if (housing.hasVideo()) {
            videoSection.visibility = View.VISIBLE
            currentVideoUrl = housing.videoUrl

            // 🟢 新增：更新下载状态
            housing.updateDownloadStatus(this)

            // 🟢 新增：设置下载状态显示
            updateVideoDownloadStatusUI(housing)

            // 设置视频描述
            if (housing.videoDescription.isNotEmpty()) {
                videoDescription.text = housing.videoDescription
                videoDescription.visibility = View.VISIBLE
            } else {
                videoDescription.visibility = View.GONE
            }

            // 显示视频缩略图（如果有）
            if (housing.videoThumbnail.isNotEmpty()) {
                // 这里可以添加图片加载逻辑，比如使用Glide或Picasso
                videoThumbnail.visibility = View.VISIBLE
                videoPlaceholder.visibility = View.GONE
            } else {
                videoThumbnail.visibility = View.GONE
                videoPlaceholder.visibility = View.VISIBLE
            }

            // 🟢 修改：根据下载状态显示播放按钮
            if (housing.canPlayVideo(this)) {
                playVideoButton.visibility = View.VISIBLE
                playVideoButton.setImageResource(android.R.drawable.ic_media_play)
                playVideoButton.isEnabled = true
            } else {
                playVideoButton.visibility = View.VISIBLE
                playVideoButton.setImageResource(android.R.drawable.ic_media_play)
                playVideoButton.isEnabled = true // 即使未下载也可以点击，但会提示下载
            }

            Log.d("HousingDetail", "视频区域已设置，视频URL: ${housing.videoUrl}")
            Log.d("HousingDetail", "视频下载状态: ${housing.videoDownloadStatus}")
        } else {
            videoSection.visibility = View.GONE
            Log.d("HousingDetail", "房源没有视频内容，隐藏视频区域")
        }
    }

    // 🟢 修改：更新视频下载状态UI，添加删除按钮控制
    private fun updateVideoDownloadStatusUI(housing: Housing) {
        // 更新下载按钮文本和状态
        when (housing.videoDownloadStatus) {
            VideoDownloadStatus.NO_VIDEO -> {
                downloadVideoButton.text = "无视频"
                downloadVideoButton.isEnabled = false
                downloadVideoButton.setBackgroundColor(ContextCompat.getColor(this, android.R.color.darker_gray))
                // 🟢 新增：无视频时隐藏删除按钮
                deleteLocalVideoButton.visibility = View.GONE
            }
            VideoDownloadStatus.NOT_DOWNLOADED -> {
                downloadVideoButton.text = "下载视频"
                downloadVideoButton.isEnabled = true
                // 🟢 修复：使用系统颜色替代 colorPrimary
                downloadVideoButton.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_blue_dark))
                // 🟢 新增：未下载时隐藏删除按钮
                deleteLocalVideoButton.visibility = View.GONE
            }
            VideoDownloadStatus.DOWNLOADED -> {
                downloadVideoButton.text = "已下载"
                downloadVideoButton.isEnabled = false
                downloadVideoButton.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))
                // 🟢 新增：已下载时显示删除按钮
                deleteLocalVideoButton.visibility = View.VISIBLE
                deleteLocalVideoButton.isEnabled = true
            }
            VideoDownloadStatus.DOWNLOADING -> {
                downloadVideoButton.text = "下载中..."
                downloadVideoButton.isEnabled = false
                downloadVideoButton.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark))
                // 🟢 新增：下载中时隐藏删除按钮
                deleteLocalVideoButton.visibility = View.GONE
            }
            VideoDownloadStatus.DOWNLOAD_FAILED -> {
                downloadVideoButton.text = "下载失败"
                downloadVideoButton.isEnabled = true
                downloadVideoButton.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_red_dark))
                // 🟢 新增：下载失败时隐藏删除按钮
                deleteLocalVideoButton.visibility = View.GONE
            }
        }

        // 🟢 新增：在视频标题区域显示下载状态
        val statusText = when (housing.videoDownloadStatus) {
            VideoDownloadStatus.NO_VIDEO -> "无视频"
            VideoDownloadStatus.NOT_DOWNLOADED -> "🔴 未下载"
            VideoDownloadStatus.DOWNLOADED -> "🟢 已下载"
            VideoDownloadStatus.DOWNLOADING -> "🟡 下载中..."
            VideoDownloadStatus.DOWNLOAD_FAILED -> "🔴 下载失败"
        }

        // 设置视频标题，包含下载状态
        videoTitle.text = "房源视频 $statusText"

        // 🟢 新增：在视频描述下方添加状态提示
        if (housing.videoDownloadStatus == VideoDownloadStatus.DOWNLOADED) {
            videoDescription.text = "${housing.videoDescription}\n\n🟢 视频已下载到本地，播放不消耗流量\n💾 可删除本地缓存释放空间"
        } else if (housing.videoDownloadStatus == VideoDownloadStatus.NOT_DOWNLOADED) {
            videoDescription.text = "${housing.videoDescription}\n\n🔴 视频未下载，播放将消耗流量\n⬇️ 请先点击下载按钮下载视频"
        } else {
            videoDescription.text = housing.videoDescription
        }
    }

    // 🎬 更新：使用新的ExoPlayer初始化方法
    private fun initializePlayer() {
        if (exoPlayer == null) {
            val trackSelector = DefaultTrackSelector(this)
            val loadControl = DefaultLoadControl.Builder().build()

            exoPlayer = ExoPlayer.Builder(this)
                .setTrackSelector(trackSelector)
                .setLoadControl(loadControl)
                .build()

            // 设置播放器监听器
            exoPlayer?.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    Log.d("ExoPlayer", "播放状态: $playbackState")
                    when (playbackState) {
                        Player.STATE_READY -> {
                            Log.d("ExoPlayer", "✅ 视频准备就绪")
                            playVideoButton.visibility = View.GONE
                            videoThumbnail.visibility = View.GONE
                            videoPlaceholder.visibility = View.GONE
                            Toast.makeText(this@HousingDetailActivity, "视频加载完成", Toast.LENGTH_SHORT).show()
                        }
                        Player.STATE_ENDED -> {
                            Log.d("ExoPlayer", "视频播放结束")
                            playVideoButton.visibility = View.VISIBLE
                        }
                        Player.STATE_BUFFERING -> {
                            Log.d("ExoPlayer", "视频缓冲中...")
                            Toast.makeText(this@HousingDetailActivity, "视频缓冲中，请耐心等待...", Toast.LENGTH_SHORT).show()
                        }
                        Player.STATE_IDLE -> {
                            Log.d("ExoPlayer", "播放器空闲")
                        }
                    }
                }

                override fun onPlayerError(error: com.google.android.exoplayer2.PlaybackException) {
                    Log.e("ExoPlayer", "❌ 播放错误: ${error.message}")
                    Log.e("ExoPlayer", "错误类型: ${error.errorCodeName}")

                    when (error.errorCode) {
                        com.google.android.exoplayer2.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        com.google.android.exoplayer2.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> {
                            Toast.makeText(this@HousingDetailActivity, "网络连接超时，请检查网络或稍后重试", Toast.LENGTH_LONG).show()
                        }
                        com.google.android.exoplayer2.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                        com.google.android.exoplayer2.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> {
                            Toast.makeText(this@HousingDetailActivity, "视频文件不存在或无法访问", Toast.LENGTH_LONG).show()
                        }
                        else -> {
                            Toast.makeText(this@HousingDetailActivity, "播放失败: ${error.message}", Toast.LENGTH_LONG).show()
                        }
                    }

                    // 恢复UI状态
                    playVideoButton.visibility = View.VISIBLE
                    videoPlaceholder.visibility = View.VISIBLE
                }
            })
        }
    }

    // 🎬 修改：播放视频方法，集成缓存逻辑
    private fun playVideo() {
        Log.d("VideoDebug", "点击播放视频")
        Log.d("VideoDebug", "当前视频URL: $currentVideoUrl")

        if (currentVideoUrl.isEmpty()) {
            Toast.makeText(this, "视频URL为空", Toast.LENGTH_SHORT).show()
            Log.e("VideoDebug", "视频URL为空，无法播放")
            return
        }

        // 检查URL格式
        if (!currentVideoUrl.startsWith("http")) {
            Toast.makeText(this, "视频URL格式不正确: $currentVideoUrl", Toast.LENGTH_LONG).show()
            Log.e("VideoDebug", "URL格式错误: $currentVideoUrl")
            return
        }

        Log.d("VideoDebug", "开始初始化播放器")
        initializePlayer()

        // 🎬 修改：使用新的播放逻辑，不自动下载
        playVideoWithUserChoice()
    }

    // 🟢 新增：用户选择播放逻辑 - 不自动下载
    private fun playVideoWithUserChoice() {
        currentHousing?.let { housing ->
            if (housing.canPlayVideo(this)) {
                // 如果已经下载，直接播放缓存视频
                Log.d("VideoPlay", "播放已下载的视频")
                playCachedVideo()
            } else {
                // 如果没有下载，提示用户先下载
                Log.d("VideoPlay", "视频未下载，提示用户下载")
                showDownloadBeforePlayDialog()
            }
        }
    }

    // 🟢 新增：显示下载提示对话框
    private fun showDownloadBeforePlayDialog() {
        AlertDialog.Builder(this)
            .setTitle("视频未下载")
            .setMessage("视频需要下载到本地后才能播放。\n\n下载后将可以离线观看，不消耗额外流量。\n\n是否现在下载？")
            .setPositiveButton("下载并播放") { dialog, which ->
                // 用户选择下载并播放
                downloadAndPlayVideo()
            }
            .setNegativeButton("仅下载") { dialog, which ->
                // 用户选择仅下载
                downloadVideoOnly()
            }
            .setNeutralButton("取消", null)
            .show()
    }

    // 🟢 新增：仅下载视频，不播放
    private fun downloadVideoOnly() {
        Log.d("VideoDownload", "开始仅下载视频: $currentVideoUrl")

        // 更新下载状态
        currentHousing?.let { housing ->
            housing.videoDownloadStatus = VideoDownloadStatus.DOWNLOADING
            updateVideoDownloadStatusUI(housing)
        }

        Toast.makeText(this, "开始下载视频...", Toast.LENGTH_SHORT).show()

        // 使用协程下载视频
        lifecycleScope.launch {
            try {
                val downloadSuccess = videoCacheManager.downloadVideoToCache(currentVideoUrl)

                // 更新下载状态
                currentHousing?.let { housing ->
                    housing.videoDownloadStatus = if (downloadSuccess) {
                        VideoDownloadStatus.DOWNLOADED
                    } else {
                        VideoDownloadStatus.DOWNLOAD_FAILED
                    }
                }

                withContext(Dispatchers.Main) {
                    updateVideoDownloadStatusUI(currentHousing!!)
                    if (downloadSuccess) {
                        Toast.makeText(this@HousingDetailActivity, "视频下载完成", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@HousingDetailActivity, "视频下载失败", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("VideoDownload", "下载视频异常: ${e.message}", e)
                currentHousing?.let { housing ->
                    housing.videoDownloadStatus = VideoDownloadStatus.DOWNLOAD_FAILED
                }
                withContext(Dispatchers.Main) {
                    updateVideoDownloadStatusUI(currentHousing!!)
                    Toast.makeText(this@HousingDetailActivity, "下载失败: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // 🎬 更新：播放已缓存的视频
    private fun playCachedVideo() {
        try {
            val cachedFile = videoCacheManager.getCachedVideoFile(currentVideoUrl)
            if (cachedFile != null && cachedFile.exists()) {
                Log.d("VideoCache", "播放缓存文件: ${cachedFile.absolutePath}")

                // 使用新的MediaItem创建方式
                val mediaItem = MediaItem.fromUri(Uri.fromFile(cachedFile))
                exoPlayer?.setMediaItem(mediaItem)
                exoPlayer?.prepare()
                exoPlayer?.playWhenReady = true

                // 🎬 更新：创建新的StyledPlayerView（替代弃用的PlayerView）
                val playerView = StyledPlayerView(this)
                playerView.player = exoPlayer
                playerView.layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                // 清空容器并添加PlayerView
                videoPlayerContainer.removeAllViews()
                videoPlayerContainer.addView(playerView)

                isVideoPlaying = true
                Log.d("VideoCache", "开始播放缓存视频")

                // 隐藏播放按钮和占位符
                playVideoButton.visibility = View.GONE
                videoPlaceholder.visibility = View.GONE

                Toast.makeText(this, "播放本地缓存视频（0消耗）", Toast.LENGTH_SHORT).show()
            } else {
                Log.e("VideoCache", "缓存文件不存在")
                Toast.makeText(this, "缓存文件不存在，请重新下载", Toast.LENGTH_SHORT).show()
                // 更新状态为未下载
                currentHousing?.let { housing ->
                    housing.videoDownloadStatus = VideoDownloadStatus.NOT_DOWNLOADED
                    updateVideoDownloadStatusUI(housing)
                }
            }
        } catch (e: Exception) {
            Log.e("VideoCache", "播放缓存视频失败: ${e.message}", e)
            Toast.makeText(this, "播放失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // 🎬 修改：下载并播放视频（消耗额度），添加状态更新
    private fun downloadAndPlayVideo() {
        Log.d("VideoCache", "开始下载视频: $currentVideoUrl")

        // 🟢 新增：更新下载状态
        currentHousing?.let { housing ->
            housing.videoDownloadStatus = VideoDownloadStatus.DOWNLOADING
            updateVideoDownloadStatusUI(housing)
        }

        // 显示下载提示
        Toast.makeText(this, "正在下载视频...", Toast.LENGTH_SHORT).show()
        playVideoButton.isEnabled = false

        // 使用协程下载视频
        lifecycleScope.launch {
            try {
                val downloadSuccess = videoCacheManager.downloadVideoToCache(currentVideoUrl)

                // 🟢 新增：更新下载状态
                currentHousing?.let { housing ->
                    housing.videoDownloadStatus = if (downloadSuccess) {
                        VideoDownloadStatus.DOWNLOADED
                    } else {
                        VideoDownloadStatus.DOWNLOAD_FAILED
                    }
                }

                if (downloadSuccess) {
                    Log.d("VideoCache", "视频下载成功，开始播放")
                    withContext(Dispatchers.Main) {
                        updateVideoDownloadStatusUI(currentHousing!!)
                        Toast.makeText(this@HousingDetailActivity, "视频下载完成", Toast.LENGTH_SHORT).show()
                        playCachedVideo()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        updateVideoDownloadStatusUI(currentHousing!!)
                        Toast.makeText(this@HousingDetailActivity, "视频下载失败，请检查网络", Toast.LENGTH_LONG).show()
                        playVideoButton.isEnabled = true
                    }
                }
            } catch (e: Exception) {
                Log.e("VideoCache", "下载视频异常: ${e.message}", e)
                // 🟢 新增：更新下载失败状态
                currentHousing?.let { housing ->
                    housing.videoDownloadStatus = VideoDownloadStatus.DOWNLOAD_FAILED
                }
                withContext(Dispatchers.Main) {
                    updateVideoDownloadStatusUI(currentHousing!!)
                    Toast.makeText(this@HousingDetailActivity, "下载失败: ${e.message}", Toast.LENGTH_LONG).show()
                    playVideoButton.isEnabled = true
                }
            }
        }
    }

    // 🎬 新增：停止视频播放
    private fun stopVideo() {
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        isVideoPlaying = false

        // 清空播放器视图
        videoPlayerContainer.removeAllViews()

        // 重新显示占位符和播放按钮
        videoPlaceholder.visibility = View.VISIBLE
        playVideoButton.visibility = View.VISIBLE

        Log.d("HousingDetail", "视频播放已停止")
    }

    // 🎬 新增：分享视频
    private fun shareVideo() {
        currentHousing?.let { housing ->
            if (housing.hasVideo()) {
                val shareText = """
                    🎬 房源视频分享
                    
                    📍 地址：${housing.address}
                    🏢 楼栋号：${housing.buildingNumber}
                    
                    📺 观看视频：${housing.videoUrl}
                    
                    ${if (housing.videoDescription.isNotEmpty()) "📝 视频描述：${housing.videoDescription}" else ""}
                    
                    ---
                    🏘️ 来自房屋租赁APP
                """.trimIndent()

                val shareIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    putExtra(Intent.EXTRA_SUBJECT, "房源视频分享：${housing.address}")
                }
                startActivity(Intent.createChooser(shareIntent, "分享房源视频"))
            } else {
                Toast.makeText(this, "该房源没有视频", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 🎬 修改：下载视频方法，使用缓存管理器
    private fun downloadVideo() {
        if (checkVideoStoragePermission()) {
            downloadVideoToExternalStorage()
        }
    }

    // 🎬 修改：下载视频到外部存储，添加状态更新
    private fun downloadVideoToExternalStorage() {
        Toast.makeText(this, "开始下载视频...", Toast.LENGTH_SHORT).show()

        // 🟢 新增：更新下载状态
        currentHousing?.let { housing ->
            housing.videoDownloadStatus = VideoDownloadStatus.DOWNLOADING
            updateVideoDownloadStatusUI(housing)
        }

        lifecycleScope.launch {
            try {
                // 先确保视频在缓存中
                val cacheSuccess = videoCacheManager.downloadVideoToCache(currentVideoUrl)

                // 🟢 新增：更新下载状态
                currentHousing?.let { housing ->
                    housing.videoDownloadStatus = if (cacheSuccess) {
                        VideoDownloadStatus.DOWNLOADED
                    } else {
                        VideoDownloadStatus.DOWNLOAD_FAILED
                    }
                }

                if (cacheSuccess) {
                    val cachedFile = videoCacheManager.getCachedVideoFile(currentVideoUrl)
                    if (cachedFile != null) {
                        // 复制到外部存储
                        val downloadDir = getDownloadDirectory()
                        val targetFile = File(downloadDir, "房源视频_${System.currentTimeMillis()}.mp4")

                        cachedFile.copyTo(targetFile, overwrite = true)

                        // 通知媒体库扫描新文件
                        val mediaScanIntent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE)
                        mediaScanIntent.data = Uri.fromFile(targetFile)
                        sendBroadcast(mediaScanIntent)

                        withContext(Dispatchers.Main) {
                            updateVideoDownloadStatusUI(currentHousing!!)
                            Toast.makeText(this@HousingDetailActivity, "视频已保存到相册", Toast.LENGTH_LONG).show()
                        }
                        Log.d("VideoDownload", "视频下载完成: ${targetFile.absolutePath}")
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        updateVideoDownloadStatusUI(currentHousing!!)
                        Toast.makeText(this@HousingDetailActivity, "视频下载失败", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("VideoDownload", "下载视频失败: ${e.message}", e)
                // 🟢 新增：更新下载失败状态
                currentHousing?.let { housing ->
                    housing.videoDownloadStatus = VideoDownloadStatus.DOWNLOAD_FAILED
                }
                withContext(Dispatchers.Main) {
                    updateVideoDownloadStatusUI(currentHousing!!)
                    Toast.makeText(this@HousingDetailActivity, "下载失败: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // 🎬 新增：检查视频下载权限
    private fun checkVideoStoragePermission(): Boolean {
        return if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            true
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                VIDEO_STORAGE_PERMISSION_REQUEST_CODE
            )
            false
        }
    }

    // 🟢 新增：显示删除本地视频确认对话框
    private fun showDeleteLocalVideoConfirmation() {
        currentHousing?.let { housing ->
            if (!housing.hasVideo()) {
                Toast.makeText(this, "该房源没有视频", Toast.LENGTH_SHORT).show()
                return
            }

            AlertDialog.Builder(this)
                .setTitle("删除本地视频")
                .setMessage("确定要删除本地缓存的视频吗？\n\n删除后可以重新下载，但会消耗流量。")
                .setPositiveButton("删除") { dialog, which ->
                    deleteLocalVideo()
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }

    // 🟢 新增：删除本地视频缓存
    private fun deleteLocalVideo() {
        currentHousing?.let { housing ->
            if (!housing.hasVideo()) {
                Toast.makeText(this, "该房源没有视频", Toast.LENGTH_SHORT).show()
                return
            }

            try {
                // 停止正在播放的视频
                stopVideo()

                // 删除本地缓存
                val success = videoCacheManager.deleteLocalVideoCache(housing.videoUrl)

                if (success) {
                    // 更新房源状态
                    housing.videoDownloadStatus = VideoDownloadStatus.NOT_DOWNLOADED
                    updateVideoDownloadStatusUI(housing)

                    Toast.makeText(this, "本地视频缓存已删除", Toast.LENGTH_SHORT).show()
                    Log.d("VideoCache", "本地视频缓存删除成功")
                } else {
                    Toast.makeText(this, "删除失败，可能文件不存在", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("VideoCache", "删除本地视频异常: ${e.message}", e)
                Toast.makeText(this, "删除失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupImagePager(imageUris: List<String>) {
        if (imageUris.isNotEmpty()) {
            val adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val view = LayoutInflater.from(parent.context)
                        .inflate(R.layout.item_detail_image, parent, false)
                    return object : RecyclerView.ViewHolder(view) {}
                }

                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    val imageView = holder.itemView.findViewById<ImageView>(R.id.image_item)
                    val imagePath = imageUris[position]
                    try {
                        val imageUri = if (imagePath.startsWith("/data/")) {
                            Uri.fromFile(File(imagePath))
                        } else {
                            Uri.parse(imagePath)
                        }
                        imageView.setImageURI(imageUri)
                    } catch (e: Exception) {
                        imageView.setImageResource(android.R.color.transparent)
                    }
                }

                override fun getItemCount(): Int = imageUris.size
            }
            viewPager.adapter = adapter
        }
    }

    private fun setupClickListeners() {
        deleteButton.setOnClickListener { showDeleteConfirmationDialog() }
        callButton.setOnClickListener { showCallConfirmationDialog() }
        shareButton.setOnClickListener { showShareOptionsDialog() }
        editButton.setOnClickListener { navigateToEditPage() }
        downloadButton.setOnClickListener { showDownloadOptionsDialog() }

        // 🎬 设置视频相关点击监听器
        playVideoButton.setOnClickListener { playVideo() }
        shareVideoButton.setOnClickListener { shareVideo() }
        downloadVideoButton.setOnClickListener { downloadVideo() }
        // 🟢 新增：删除本地视频按钮监听
        deleteLocalVideoButton.setOnClickListener { showDeleteLocalVideoConfirmation() }
        fullscreenButton.setOnClickListener {
            Toast.makeText(this, "全屏功能开发中...", Toast.LENGTH_SHORT).show()
        }

        // 点击视频容器也可以播放
        videoPlayerContainer.setOnClickListener {
            if (!isVideoPlaying) {
                playVideo()
            }
        }
    }

    // 🎬 修改权限请求结果处理
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            STORAGE_PERMISSION_REQUEST_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    currentHousing?.let { housing ->
                        downloadAllImages(housing)
                    }
                } else {
                    Toast.makeText(this, "需要存储权限才能下载图片", Toast.LENGTH_LONG).show()
                }
            }
            VIDEO_STORAGE_PERMISSION_REQUEST_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    downloadVideoToExternalStorage()
                } else {
                    Toast.makeText(this, "需要存储权限才能下载视频", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // 🎬 修改：在Activity生命周期中管理播放器
    override fun onPause() {
        super.onPause()
        exoPlayer?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        exoPlayer?.release()
        exoPlayer = null
        // 注意：VideoCacheManager 不需要手动释放，系统会自动管理
    }

    // 以下为原有方法保持不变...
    private fun showDownloadOptionsDialog() {
        currentHousing?.let { housing ->
            if (housing.imageUris.isEmpty()) {
                Toast.makeText(this, "没有可下载的图片", Toast.LENGTH_SHORT).show()
                return@let
            }

            val options = arrayOf("下载所有图片", "下载当前显示的图片")

            AlertDialog.Builder(this)
                .setTitle("下载图片")
                .setItems(options) { dialog, which ->
                    when (which) {
                        0 -> downloadAllImages(housing)
                        1 -> downloadCurrentImage(housing)
                    }
                    dialog.dismiss()
                }
                .setNegativeButton("取消") { dialog, _ -> dialog.dismiss() }
                .show()
        }
    }

    private fun downloadAllImages(housing: Housing) {
        if (checkStoragePermission()) {
            performDownloadAllImages(housing)
        }
    }

    private fun downloadCurrentImage(housing: Housing) {
        if (housing.imageUris.isEmpty()) {
            Toast.makeText(this, "没有可下载的图片", Toast.LENGTH_SHORT).show()
            return
        }

        val currentPosition = viewPager.currentItem
        if (currentPosition < housing.imageUris.size) {
            if (checkStoragePermission()) {
                performDownloadSingleImage(housing.imageUris[currentPosition], currentPosition + 1)
            }
        }
    }

    private fun checkStoragePermission(): Boolean {
        return if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            true
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                STORAGE_PERMISSION_REQUEST_CODE
            )
            false
        }
    }

    private fun performDownloadAllImages(housing: Housing) {
        try {
            val downloadDir = getDownloadDirectory()
            var successCount = 0

            housing.imageUris.forEachIndexed { index, imagePath ->
                if (copyImageToDownload(imagePath, downloadDir, index + 1)) {
                    successCount++
                }
            }

            if (successCount > 0) {
                Toast.makeText(this, "成功下载 $successCount 张图片到相册", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "下载失败，请检查权限", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e("HousingDetail", "下载所有图片失败: ${e.message}", e)
            Toast.makeText(this, "下载失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun performDownloadSingleImage(imagePath: String, imageNumber: Int) {
        try {
            val downloadDir = getDownloadDirectory()
            if (copyImageToDownload(imagePath, downloadDir, imageNumber)) {
                Toast.makeText(this, "图片已保存到相册", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "下载失败", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e("HousingDetail", "下载单张图片失败: ${e.message}", e)
            Toast.makeText(this, "下载失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getDownloadDirectory(): File {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val appDir = File(downloadsDir, "房屋租赁APP")
        if (!appDir.exists()) {
            appDir.mkdirs()
        }
        return appDir
    }

    private fun copyImageToDownload(originalPath: String, targetDir: File, imageNumber: Int): Boolean {
        return try {
            val originalFile = File(originalPath)
            if (!originalFile.exists()) {
                Log.e("HousingDetail", "原文件不存在: $originalPath")
                return false
            }

            val timestamp = System.currentTimeMillis()
            val targetFile = File(targetDir, "房源图片_${timestamp}_${imageNumber}.jpg")

            originalFile.inputStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }

            val mediaScanIntent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE)
            mediaScanIntent.data = Uri.fromFile(targetFile)
            sendBroadcast(mediaScanIntent)

            Log.d("HousingDetail", "图片下载完成: ${targetFile.absolutePath}")
            true
        } catch (e: Exception) {
            Log.e("HousingDetail", "复制图片失败: ${e.message}")
            false
        }
    }

    private fun showDeleteConfirmationDialog() {
        currentHousing?.let { housing ->
            AlertDialog.Builder(this)
                .setTitle("确认删除")
                .setMessage("确定要删除这个房源吗？此操作不可恢复。")
                .setPositiveButton("删除") { dialog, which -> performDelete() }
                .setNegativeButton("取消", null)
                .show()
        }
    }

    private fun performDelete() {
        currentHousing?.let { housing ->
            // 🟢 新增：删除房源前先删除OSS视频文件
            deleteOSSVideoFile(housing)

            // 原有的删除逻辑
            HousingDataSource.deleteHousing(housing)
            Toast.makeText(this, "房源已删除", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    // 🟢 新增：删除OSS视频文件
    private fun deleteOSSVideoFile(housing: Housing) {
        if (!housing.hasVideo()) {
            Log.d("OSSDelete", "房源没有视频，跳过OSS删除")
            return
        }

        // 从视频URL中提取文件名
        val fileName = extractFileNameFromUrl(housing.videoUrl)
        if (fileName.isEmpty()) {
            Log.e("OSSDelete", "无法从URL提取文件名: ${housing.videoUrl}")
            return
        }

        Log.d("OSSDelete", "开始删除OSS视频文件: $fileName")

        // 使用协程异步删除OSS文件
        lifecycleScope.launch {
            try {
                val ossService = OSSService(this@HousingDetailActivity)
                val success = ossService.deleteVideo(fileName)

                if (success) {
                    Log.d("OSSDelete", "✅ OSS视频文件删除成功: $fileName")
                } else {
                    Log.e("OSSDelete", "❌ OSS视频文件删除失败: $fileName")
                    // 即使OSS删除失败，也继续删除本地房源，但记录错误
                    Toast.makeText(this@HousingDetailActivity, "云端视频删除失败，但房源已删除", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Log.e("OSSDelete", "❌ 删除OSS视频异常: ${e.message}", e)
                // 即使有异常，也继续删除本地房源
                Toast.makeText(this@HousingDetailActivity, "云端视频删除异常，但房源已删除", Toast.LENGTH_LONG).show()
            }
        }
    }

    // 🟢 新增：从URL中提取文件名
    private fun extractFileNameFromUrl(videoUrl: String): String {
        return try {
            if (videoUrl.contains(OSSConfig.BUCKET_NAME)) {
                // 从OSS URL中提取文件名
                if (videoUrl.contains("/${OSSConfig.BUCKET_NAME}/")) {
                    videoUrl.substringAfter("/${OSSConfig.BUCKET_NAME}/")
                } else {
                    videoUrl.substringAfter("${OSSConfig.BUCKET_NAME}.oss-${OSSConfig.REGION}.aliyuncs.com/")
                }
            } else {
                // 普通URL，取最后一部分
                videoUrl.substringAfterLast("/")
            }
        } catch (e: Exception) {
            Log.e("OSSDelete", "提取文件名失败: ${e.message}", e)
            ""
        }
    }

    private fun showCallConfirmationDialog() {
        currentHousing?.let { housing ->
            AlertDialog.Builder(this)
                .setTitle("拨打电话")
                .setMessage("确定要拨打 ${housing.phone} 吗？")
                .setPositiveButton("拨打") { dialog, which -> makePhoneCall() }
                .setNegativeButton("取消", null)
                .show()
        }
    }

    private fun makePhoneCall() {
        currentHousing?.let { housing ->
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:${housing.phone}")
            }
            startActivity(intent)
        }
    }

    private fun showShareOptionsDialog() {
        currentHousing?.let { housing ->
            val options = mutableListOf<String>()

            options.add("分享文字")

            if (housing.imageUris.isNotEmpty()) {
                options.add("分享图片")
            }

            // 🎬 新增视频分享选项
            if (housing.hasVideo()) {
                options.add("分享视频")
            }

            AlertDialog.Builder(this)
                .setTitle("选择分享方式")
                .setItems(options.toTypedArray()) { dialog, which ->
                    when (options[which]) {
                        "分享文字" -> shareTextOnly(housing)
                        "分享图片" -> shareAllImagesWithText(housing)
                        "分享视频" -> shareVideo()
                    }
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }

    private fun buildShareText(housing: Housing): String {
        val propertyTypeDisplay = housing.getPropertyTypeDisplay()
        val propertyTypeText = if (propertyTypeDisplay.isNotEmpty()) " | ${propertyTypeDisplay}" else ""

        return """
            🏠 优质房源信息 🏠
            
            📍 地址：${housing.address}
            🏢 楼栋号：${housing.buildingNumber}
            🏢 楼层：${housing.floor}
            📐 面积：${housing.area} ㎡
            💰 价格：${housing.price} ${housing.priceUnit}$propertyTypeText
            
            📝 房源描述：
            ${if (housing.description.isNotEmpty()) housing.description else "暂无详细描述"}
            
            ---
            🏘️ 来自房屋租赁APP
            📱 更多优质房源等你发现！
        """.trimIndent()
    }

    private fun shareTextOnly(housing: Housing) {
        val shareText = buildShareText(housing)

        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            putExtra(Intent.EXTRA_SUBJECT, "房源分享：${housing.address}")
        }
        startActivity(Intent.createChooser(shareIntent, "分享房源信息"))
    }

    private fun copyImageToCache(originalPath: String): Uri? {
        return try {
            val originalFile = File(originalPath)
            if (!originalFile.exists()) {
                Log.e("HousingDetail", "原文件不存在: $originalPath")
                return null
            }

            val cacheFile = File(cacheDir, "share_image_${System.currentTimeMillis()}.jpg")

            originalFile.inputStream().use { input ->
                FileOutputStream(cacheFile).use { output ->
                    input.copyTo(output)
                }
            }

            Log.d("HousingDetail", "图片复制完成: ${cacheFile.absolutePath}")

            FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                cacheFile
            )
        } catch (e: Exception) {
            Log.e("HousingDetail", "复制图片失败: ${e.message}")
            null
        }
    }

    private fun shareAllImagesWithText(housing: Housing) {
        try {
            if (housing.imageUris.isEmpty()) {
                shareTextOnly(housing)
                return
            }

            val imageUris = ArrayList<Uri>()
            housing.imageUris.forEach { path ->
                val uri = copyImageToCache(path)
                if (uri != null) {
                    imageUris.add(uri)
                }
            }

            if (imageUris.isEmpty()) {
                Toast.makeText(this, "没有可分享的图片", Toast.LENGTH_SHORT).show()
                shareTextOnly(housing)
                return
            }

            val shareText = buildShareText(housing)

            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND_MULTIPLE
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, imageUris)
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(Intent.createChooser(shareIntent, "分享房源图片集"))

        } catch (e: Exception) {
            Log.e("HousingDetail", "分享多图失败: ${e.message}")
            shareImageWithText(housing)
        }
    }

    private fun shareImageWithText(housing: Housing) {
        try {
            if (housing.imageUris.isEmpty()) {
                shareTextOnly(housing)
                return
            }

            val cachedImageUri = copyImageToCache(housing.imageUris[0])
            if (cachedImageUri == null) {
                Toast.makeText(this, "图片处理失败", Toast.LENGTH_SHORT).show()
                shareTextOnly(housing)
                return
            }

            val shareText = buildShareText(housing)

            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, cachedImageUri)
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, "房源信息")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(Intent.createChooser(shareIntent, "分享房源信息"))

        } catch (e: Exception) {
            Log.e("HousingDetail", "分享失败: ${e.message}")
            shareTextOnly(housing)
        }
    }

    private fun navigateToEditPage() {
        Log.d("HousingDetail", "点击编辑按钮")
        try {
            currentHousing?.let { housing ->
                Log.d("HousingDetail", "准备跳转到编辑页，房源: ${housing.address}")
                val intent = Intent(this, AddHousingActivity::class.java).apply {
                    @Suppress("DEPRECATION")
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        putExtra("EDIT_HOUSING", housing)
                    } else {
                        putExtra("EDIT_HOUSING", housing as Serializable)
                    }
                    putExtra("IS_EDIT_MODE", true)
                }
                Log.d("HousingDetail", "Intent创建完成，开始跳转")
                startActivity(intent)
                Log.d("HousingDetail", "跳转完成")
            } ?: run {
                Log.e("HousingDetail", "currentHousing为null")
                Toast.makeText(this, "房源信息不存在", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e("HousingDetail", "跳转到编辑页失败: ${e.message}", e)
            Toast.makeText(this, "打开编辑页失败", Toast.LENGTH_SHORT).show()
        }
    }
}