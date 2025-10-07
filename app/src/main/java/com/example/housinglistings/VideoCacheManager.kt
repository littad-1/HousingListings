package com.example.housinglistings

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class VideoCacheManager(private val context: Context) {

    private val cacheDir: File by lazy {
        File(context.filesDir, "video_cache").apply {
            if (!exists()) {
                mkdirs()
            }
        }
    }

    // 检查视频是否已缓存
    fun isVideoCached(videoUrl: String): Boolean {
        val cachedFile = getCachedFile(videoUrl)
        return cachedFile.exists() && cachedFile.length() > 0
    }

    // 获取缓存的视频文件
    fun getCachedVideoFile(videoUrl: String): File? {
        val cachedFile = getCachedFile(videoUrl)
        return if (cachedFile.exists() && cachedFile.length() > 0) {
            Log.d("VideoCacheManager", "使用缓存文件: ${cachedFile.absolutePath}")
            cachedFile
        } else {
            Log.d("VideoCacheManager", "缓存文件不存在或为空: ${cachedFile.name}")
            null
        }
    }

    // 下载视频到缓存（消耗额度）- 使用签名URL
    suspend fun downloadVideoToCache(videoUrl: String): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                val cachedFile = getCachedFile(videoUrl)

                // 如果已有缓存且文件正常，直接返回
                if (cachedFile.exists() && cachedFile.length() > 0) {
                    Log.d("VideoCacheManager", "视频已缓存，跳过下载: ${cachedFile.name}")
                    return@withContext true
                }

                Log.d("VideoCacheManager", "开始下载视频: $videoUrl")

                // 确保目录存在
                if (!cachedFile.parentFile.exists()) {
                    cachedFile.parentFile.mkdirs()
                    Log.d("VideoCacheManager", "创建目录: ${cachedFile.parentFile.absolutePath}")
                }

                // 生成带签名的URL（解决私有Bucket访问问题）
                val signedUrl = generateSignedDownloadUrl(videoUrl)

                val finalDownloadUrl = if (signedUrl.isNotEmpty()) {
                    Log.d("VideoCacheManager", "使用签名URL下载")
                    signedUrl
                } else {
                    Log.d("VideoCacheManager", "使用原始URL下载")
                    videoUrl
                }

                // 使用HttpURLConnection下载
                val url = URL(finalDownloadUrl)
                val connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 30000
                connection.readTimeout = 30000
                connection.requestMethod = "GET"

                // 添加必要的请求头
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 ( compatible ) ")
                connection.setRequestProperty("Accept", "*/*")

                val responseCode = connection.responseCode
                Log.d("VideoCacheManager", "下载响应码: $responseCode")

                if (responseCode != HttpURLConnection.HTTP_OK) {
                    Log.e("VideoCacheManager", "下载失败，响应码: $responseCode")
                    connection.disconnect()
                    return@withContext false
                }

                val inputStream = connection.inputStream
                val outputStream = FileOutputStream(cachedFile)

                try {
                    inputStream.use { input ->
                        outputStream.use { output ->
                            input.copyTo(output)
                        }
                    }

                    // 验证下载的文件
                    if (cachedFile.exists() && cachedFile.length() > 0) {
                        Log.d("VideoCacheManager", "视频下载缓存成功: ${cachedFile.absolutePath} (${cachedFile.length()} bytes)")
                        true
                    } else {
                        Log.e("VideoCacheManager", "下载的文件无效或为空")
                        // 删除无效文件
                        cachedFile.delete()
                        false
                    }
                } catch (e: Exception) {
                    Log.e("VideoCacheManager", "文件流操作失败: ${e.message}", e)
                    // 删除可能损坏的文件
                    cachedFile.delete()
                    false
                } finally {
                    connection.disconnect()
                }
            }
        } catch (e: Exception) {
            Log.e("VideoCacheManager", "下载视频失败: ${e.message}", e)
            // 删除可能损坏的缓存文件
            try {
                val cachedFile = getCachedFile(videoUrl)
                cachedFile.delete()
            } catch (deleteE: Exception) {
                Log.e("VideoCacheManager", "删除损坏缓存失败: ${deleteE.message}")
            }
            false
        }
    }

    // 生成带签名的下载URL
    private fun generateSignedDownloadUrl(videoUrl: String): String {
        return try {
            // 检查是否是OSS URL
            if (!videoUrl.contains(OSSConfig.BUCKET_NAME) || !videoUrl.contains("oss-cn-hangzhou")) {
                Log.d("VideoCacheManager", "不是OSS URL，不需要签名: $videoUrl")
                return ""
            }

            // 从URL中提取文件名
            val fileName = if (videoUrl.contains("/${OSSConfig.BUCKET_NAME}/")) {
                videoUrl.substringAfter("/${OSSConfig.BUCKET_NAME}/")
            } else {
                videoUrl.substringAfter("${OSSConfig.BUCKET_NAME}.oss-${OSSConfig.REGION}.aliyuncs.com/")
            }

            Log.d("VideoCacheManager", "提取的文件名: $fileName")

            // 使用OSSService生成签名URL
            val ossService = OSSService(context)
            val signedUrl = ossService.generateSignedUrl(fileName)

            if (signedUrl.isNotEmpty()) {
                Log.d("VideoCacheManager", "签名URL生成成功")
                signedUrl
            } else {
                Log.e("VideoCacheManager", "签名URL生成失败")
                ""
            }
        } catch (e: Exception) {
            Log.e("VideoCacheManager", "生成签名URL异常: ${e.message}", e)
            ""
        }
    }

    // 获取缓存文件对象（处理子目录）
    private fun getCachedFile(videoUrl: String): File {
        val fileName = getFileNameFromUrl(videoUrl)

        // 如果文件名包含路径分隔符，需要创建子目录
        return if (fileName.contains("/")) {
            val file = File(cacheDir, fileName)
            // 确保父目录存在
            if (!file.parentFile.exists()) {
                file.parentFile.mkdirs()
            }
            file
        } else {
            File(cacheDir, fileName)
        }
    }

    // ==================== 新增功能：删除本地视频缓存 ====================

    /**
     * 删除单个本地视频缓存（不删除OSS文件）
     * 用于释放App存储空间，但保留云端视频
     */
    fun deleteLocalVideoCache(videoUrl: String): Boolean {
        return try {
            val cachedFile = getCachedFile(videoUrl)
            if (cachedFile.exists()) {
                val fileSize = cachedFile.length()
                val deleted = cachedFile.delete()

                if (deleted) {
                    Log.d("VideoCacheManager", "✅ 删除本地视频缓存成功: ${cachedFile.name} (${formatFileSize(fileSize)})")

                    // 如果目录为空，删除空目录
                    cleanupEmptyDirectories(cachedFile.parentFile)
                } else {
                    Log.e("VideoCacheManager", "❌ 删除本地视频缓存失败: ${cachedFile.name}")
                }

                deleted
            } else {
                Log.d("VideoCacheManager", "📝 本地缓存文件不存在: ${cachedFile.name}")
                true // 文件不存在也算删除成功
            }
        } catch (e: Exception) {
            Log.e("VideoCacheManager", "❌ 删除本地缓存异常: ${e.message}", e)
            false
        }
    }

    /**
     * 批量删除本地视频缓存
     */
    fun deleteLocalVideoCaches(videoUrls: List<String>): Map<String, Boolean> {
        val results = mutableMapOf<String, Boolean>()
        var successCount = 0

        videoUrls.forEach { videoUrl ->
            val success = deleteLocalVideoCache(videoUrl)
            results[videoUrl] = success
            if (success) successCount++
        }

        Log.d("VideoCacheManager", "📊 批量删除本地缓存完成: $successCount/${videoUrls.size} 成功")
        return results
    }

    /**
     * 根据房源ID删除相关的本地视频缓存
     */
    fun deleteLocalVideoCacheByHousingId(housingId: String): Boolean {
        return try {
            val cacheFiles = getAllCachedFiles()
            var deletedCount = 0
            var totalCount = 0

            cacheFiles.forEach { file ->
                if (file.name.contains(housingId)) {
                    totalCount++
                    if (file.delete()) {
                        deletedCount++
                        Log.d("VideoCacheManager", "✅ 删除房源相关缓存: ${file.name}")

                        // 清理空目录
                        cleanupEmptyDirectories(file.parentFile)
                    }
                }
            }

            val success = deletedCount == totalCount
            Log.d("VideoCacheManager", "🏠 删除房源[$housingId]缓存: $deletedCount/$totalCount 成功")
            success
        } catch (e: Exception) {
            Log.e("VideoCacheManager", "❌ 删除房源缓存异常: ${e.message}", e)
            false
        }
    }

    /**
     * 清理空目录
     */
    private fun cleanupEmptyDirectories(directory: File) {
        try {
            var currentDir = directory
            // 向上清理直到缓存根目录
            while (currentDir != cacheDir && currentDir.exists() && currentDir.isDirectory) {
                val files = currentDir.listFiles()
                if (files == null || files.isEmpty()) {
                    val deleted = currentDir.delete()
                    if (deleted) {
                        Log.d("VideoCacheManager", "🗂️ 删除空目录: ${currentDir.absolutePath}")
                        currentDir = currentDir.parentFile
                    } else {
                        break
                    }
                } else {
                    break
                }
            }
        } catch (e: Exception) {
            Log.e("VideoCacheManager", "清理空目录异常: ${e.message}", e)
        }
    }

    /**
     * 获取所有缓存文件（用于批量操作）
     */
    private fun getAllCachedFiles(): List<File> {
        val fileList = mutableListOf<File>()
        fun collectFiles(file: File) {
            if (file.isDirectory) {
                file.listFiles()?.forEach { child ->
                    collectFiles(child)
                }
            } else if (file.isFile) {
                fileList.add(file)
            }
        }
        collectFiles(cacheDir)
        return fileList
    }

    /**
     * 格式化文件大小显示
     */
    private fun formatFileSize(size: Long): String {
        return when {
            size < 1024 -> "$size B"
            size < 1024 * 1024 -> "${size / 1024} KB"
            else -> "${size / (1024 * 1024)} MB"
        }
    }

    // ==================== 原有功能保持不变 ====================

    // 删除单个视频缓存（不删除OSS文件）- 保持原有suspend版本
    suspend fun deleteVideoCache(videoUrl: String): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                deleteLocalVideoCache(videoUrl)
            }
        } catch (e: Exception) {
            Log.e("VideoCacheManager", "删除缓存失败: ${e.message}", e)
            false
        }
    }

    // 清理所有缓存
    suspend fun clearAllCache(): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                var successCount = 0
                var totalCount = 0

                // 递归删除缓存目录下的所有文件和子目录
                fun deleteRecursive(file: File) {
                    if (file.isDirectory) {
                        file.listFiles()?.forEach { child ->
                            deleteRecursive(child)
                        }
                    }
                    if (file != cacheDir) { // 不删除缓存根目录
                        totalCount++
                        if (file.delete()) {
                            successCount++
                        } else {
                            Log.e("VideoCacheManager", "删除失败: ${file.absolutePath}")
                        }
                    }
                }

                cacheDir.listFiles()?.forEach { file ->
                    deleteRecursive(file)
                }

                val result = successCount == totalCount
                Log.d("VideoCacheManager", "缓存清理完成: $successCount/$totalCount 个文件，结果: $result")
                result
            }
        } catch (e: Exception) {
            Log.e("VideoCacheManager", "清理缓存失败: ${e.message}", e)
            false
        }
    }

    // 获取缓存大小
    suspend fun getCacheSize(): Long {
        return withContext(Dispatchers.IO) {
            fun getFolderSize(file: File): Long {
                var size = 0L
                if (file.isDirectory) {
                    file.listFiles()?.forEach { child ->
                        size += getFolderSize(child)
                    }
                } else {
                    size += file.length()
                }
                return size
            }
            getFolderSize(cacheDir)
        }
    }

    // 获取缓存文件数量
    fun getCacheFileCount(): Int {
        fun countFiles(file: File): Int {
            var count = 0
            if (file.isDirectory) {
                file.listFiles()?.forEach { child ->
                    count += countFiles(child)
                }
            } else if (file.isFile && file.length() > 0) {
                count++
            }
            return count
        }
        return countFiles(cacheDir)
    }

    // 获取缓存目录路径（用于调试）
    fun getCacheDirectoryPath(): String {
        return cacheDir.absolutePath
    }

    // 获取缓存文件列表（用于调试）
    fun getCachedFileList(): List<String> {
        val fileList = mutableListOf<String>()
        fun listFiles(file: File, indent: String = "") {
            if (file.isDirectory) {
                fileList.add("$indent[${file.name}]/")
                file.listFiles()?.forEach { child ->
                    listFiles(child, "$indent  ")
                }
            } else {
                fileList.add("$indent${file.name} (${formatFileSize(file.length())})")
            }
        }
        listFiles(cacheDir)
        return fileList
    }

    private fun getFileNameFromUrl(url: String): String {
        // 处理OSS URL和普通URL
        return if (url.contains(OSSConfig.BUCKET_NAME)) {
            // 从OSS URL中提取文件名（保持目录结构）
            if (url.contains("/${OSSConfig.BUCKET_NAME}/")) {
                url.substringAfter("/${OSSConfig.BUCKET_NAME}/")
            } else {
                url.substringAfter("${OSSConfig.BUCKET_NAME}.oss-${OSSConfig.REGION}.aliyuncs.com/")
            }
        } else {
            // 普通URL，取最后一部分
            url.substringAfterLast("/")
        }
    }
}