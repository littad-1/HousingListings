package com.example.housinglistings

import android.content.Context
import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.*
import java.util.UUID

data class Housing(
    val id: String = UUID.randomUUID().toString(),
    val address: String,
    val floor: String,
    val area: String,
    val price: String,
    val priceUnit: String = "元/月",
    val phone: String = "",
    val description: String = "",
    val imageUris: List<String> = emptyList(),
    val isDraft: Boolean = false,
    val buildingNumber: String = "",
    val propertyType: String = "",
    val createdDate: String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()),
    var lastModifiedDate: String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()),

    // 🟢 视频相关字段
    val videoUrl: String = "", // OSS视频链接
    val videoThumbnail: String = "", // 视频缩略图
    val videoDescription: String = "", // 视频描述

    // 🟢 新增：视频下载状态
    var videoDownloadStatus: VideoDownloadStatus = VideoDownloadStatus.NOT_DOWNLOADED
) : Serializable {

    // 获取显示用的房源类型文本
    fun getPropertyTypeDisplay(): String {
        return when (propertyType) {
            "rent" -> "租房"
            "secondhand" -> "二手房"
            else -> ""
        }
    }

    // 🟢 检查是否有视频
    fun hasVideo(): Boolean {
        return videoUrl.isNotEmpty() && videoUrl.startsWith("http")
    }

    // 🟢 更新下载状态
    fun updateDownloadStatus(context: Context) {
        if (!hasVideo()) {
            videoDownloadStatus = VideoDownloadStatus.NO_VIDEO
            return
        }

        val cacheManager = VideoCacheManager(context)
        videoDownloadStatus = if (cacheManager.isVideoCached(videoUrl)) {
            VideoDownloadStatus.DOWNLOADED
        } else {
            VideoDownloadStatus.NOT_DOWNLOADED
        }
    }

    // 🟢 获取下载状态文本
    fun getDownloadStatusText(context: Context): String {
        updateDownloadStatus(context)
        return when (videoDownloadStatus) {
            VideoDownloadStatus.NO_VIDEO -> "暂无视频"
            VideoDownloadStatus.NOT_DOWNLOADED -> "未下载"
            VideoDownloadStatus.DOWNLOADED -> "已下载"
            VideoDownloadStatus.DOWNLOADING -> "下载中..."
            VideoDownloadStatus.DOWNLOAD_FAILED -> "下载失败"
        }
    }

    // 🟢 获取下载状态颜色（用于UI显示）
    fun getDownloadStatusColor(context: Context): Int {
        updateDownloadStatus(context)
        return when (videoDownloadStatus) {
            VideoDownloadStatus.NO_VIDEO -> android.R.color.darker_gray
            VideoDownloadStatus.NOT_DOWNLOADED -> android.R.color.holo_red_dark
            VideoDownloadStatus.DOWNLOADED -> android.R.color.holo_green_dark
            VideoDownloadStatus.DOWNLOADING -> android.R.color.holo_orange_dark
            VideoDownloadStatus.DOWNLOAD_FAILED -> android.R.color.holo_red_dark
        }
    }

    // 🟢 是否可以播放视频（有视频且已下载）
    fun canPlayVideo(context: Context): Boolean {
        updateDownloadStatus(context)
        return hasVideo() && videoDownloadStatus == VideoDownloadStatus.DOWNLOADED
    }

    // 🟢 是否可以下载视频（有视频但未下载）
    fun canDownloadVideo(context: Context): Boolean {
        updateDownloadStatus(context)
        return hasVideo() && videoDownloadStatus == VideoDownloadStatus.NOT_DOWNLOADED
    }

    // 🟢 获取本地缓存文件（如果已下载）
    fun getLocalVideoFile(context: Context): java.io.File? {
        if (!canPlayVideo(context)) {
            return null
        }
        val cacheManager = VideoCacheManager(context)
        return cacheManager.getCachedVideoFile(videoUrl)
    }

    // 🟢 开始下载视频
    suspend fun downloadVideo(context: Context): Boolean {
        if (!hasVideo()) {
            return false
        }

        videoDownloadStatus = VideoDownloadStatus.DOWNLOADING
        val cacheManager = VideoCacheManager(context)
        val success = cacheManager.downloadVideoToCache(videoUrl)

        videoDownloadStatus = if (success) {
            VideoDownloadStatus.DOWNLOADED
        } else {
            VideoDownloadStatus.DOWNLOAD_FAILED
        }

        return success
    }

    // 🟢 删除本地视频缓存
    fun deleteLocalVideoCache(context: Context): Boolean {
        if (!hasVideo()) {
            return true
        }

        val cacheManager = VideoCacheManager(context)
        val success = cacheManager.deleteLocalVideoCache(videoUrl)

        if (success) {
            videoDownloadStatus = VideoDownloadStatus.NOT_DOWNLOADED
        }

        return success
    }

    // 🟢 从文件名中提取房源ID（用于删除OSS文件时匹配）
    fun extractHousingIdFromVideoUrl(): String? {
        if (!hasVideo()) return null

        // 从视频URL中提取文件名，然后从文件名中提取房源ID
        val fileName = videoUrl.substringAfterLast("/")
        val pattern = "housing_(.*?)_\\d+_\\d+\\.mp4".toRegex()
        val matchResult = pattern.find(fileName)
        return matchResult?.groupValues?.get(1)
    }

    // 复制方法，用于更新修改时间
    fun copyWithNewModifyTime(): Housing {
        return this.copy(
            lastModifiedDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        )
    }

    // 🟢 复制方法，包含视频状态
    fun copyWithVideoUpdate(
        videoUrl: String = this.videoUrl,
        videoThumbnail: String = this.videoThumbnail,
        videoDescription: String = this.videoDescription,
        videoDownloadStatus: VideoDownloadStatus = this.videoDownloadStatus
    ): Housing {
        return this.copy(
            videoUrl = videoUrl,
            videoThumbnail = videoThumbnail,
            videoDescription = videoDescription,
            videoDownloadStatus = videoDownloadStatus,
            lastModifiedDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        )
    }

    // 调试方法 - 🟢 更新：添加视频信息
    fun debugInfo(): String {
        return "Housing(id=$id, address='$address', propertyType='$propertyType', " +
                "priceUnit='$priceUnit', hasVideo=${hasVideo()}, videoUrl='$videoUrl', " +
                "videoDescription='$videoDescription', downloadStatus=$videoDownloadStatus)"
    }
}

// 🟢 视频下载状态枚举
enum class VideoDownloadStatus {
    NO_VIDEO,           // 没有视频
    NOT_DOWNLOADED,     // 有视频但未下载
    DOWNLOADED,         // 已下载到本地
    DOWNLOADING,        // 下载中
    DOWNLOAD_FAILED     // 下载失败
}