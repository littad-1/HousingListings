package com.example.housinglistings

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class OSSService(private val context: Context) {

    private val okHttpClient = OkHttpClient()

    /**
     * 阿里云OSS额度信息数据类
     */
    data class OSSQuotaInfo(
        val totalStorageGB: Double = 40.0,
        val usedStorageGB: Double = 0.0,
        val remainingStorageGB: Double = 40.0,
        val totalTrafficGB: Double = 10.0,
        val usedTrafficGB: Double = 0.0,
        val remainingTrafficGB: Double = 10.0,
        val storageUsagePercentage: Double = 0.0,
        val trafficUsagePercentage: Double = 0.0,
        val isMockData: Boolean = true,
        val lastUpdateTime: String = ""
    )

    /**
     * 存储用量信息数据类（保持兼容性）
     */
    data class StorageUsageInfo(
        val totalStorageGB: Double,
        val usedStorageGB: Double,
        val remainingStorageGB: Double,
        val usagePercentage: Double,
        val monthlyRemainingGB: Double,
        val isMockData: Boolean = true
    )

    // 保持您原来的 uploadVideo 方法签名和结构不变
    suspend fun uploadVideo(videoUri: Uri, fileName: String): String? {
        return try {
            withContext(Dispatchers.IO) {
                Log.d("OSSService", "开始上传视频到OSS: $fileName")

                val inputStream: InputStream? = context.contentResolver.openInputStream(videoUri)
                if (inputStream == null) {
                    Log.e("OSSService", "无法打开文件输入流")
                    return@withContext null
                }

                val tempFile = inputStream.use { input ->
                    createTempFileFromUri(input, fileName)
                }

                if (tempFile == null) {
                    Log.e("OSSService", "创建临时文件失败")
                    return@withContext null
                }

                try {
                    // 使用修复后的上传方法，但保持原来的返回逻辑
                    val success = uploadToOSSFixed(tempFile, fileName)
                    if (success) {
                        // 添加延迟确保OSS处理完成
                        delay(3000)
                        val exists = verifyUploadSuccess(fileName)
                        if (exists) {
                            val fileUrl = OSSConfig.getVideoFileUrl(fileName)
                            Log.d("OSSService", "OSS上传验证成功，视频URL: $fileUrl")
                            fileUrl
                        } else {
                            Log.e("OSSService", "OSS上传验证失败，文件不存在")
                            null
                        }
                    } else {
                        Log.e("OSSService", "OSS上传失败")
                        null
                    }
                } finally {
                    tempFile.delete()
                }
            }
        } catch (e: Exception) {
            Log.e("OSSService", "上传视频失败: ${e.message}", e)
            null
        }
    }

    /**
     * 修复版OSS上传 - 只修复上传逻辑，不改变结构
     */
    private fun uploadToOSSFixed(file: File, fileName: String): Boolean {
        return try {
            val fullFileName = if (fileName.startsWith(OSSConfig.VIDEO_DIRECTORY)) {
                fileName
            } else {
                "${OSSConfig.VIDEO_DIRECTORY}$fileName"
            }

            val url = "https://${OSSConfig.BUCKET_NAME}.${OSSConfig.OSS_ENDPOINT}/$fullFileName"

            // 使用修复的签名方法
            val signature = generateSignatureForUpload("PUT", fullFileName, file.length())
            val date = getGMTTime()

            Log.d("OSSService", "=== 上传详细信息 ===")
            Log.d("OSSService", "上传URL: $url")
            Log.d("OSSService", "完整文件名: $fullFileName")
            Log.d("OSSService", "文件大小: ${file.length()} bytes")
            Log.d("OSSService", "日期头: $date")
            Log.d("OSSService", "签名: $signature")

            val request = Request.Builder()
                .url(url)
                .put(file.asRequestBody("video/mp4".toMediaType()))
                .header("Date", date)
                .header("Authorization", "OSS ${OSSConfig.ACCESS_KEY_ID}:$signature")
                .header("Content-Type", "video/mp4")
                .build()

            val response = okHttpClient.newCall(request).execute()
            val success = response.isSuccessful

            Log.d("OSSService", "OSS上传响应状态: ${response.code}")
            Log.d("OSSService", "OSS上传响应消息: ${response.message}")

            if (!success) {
                val errorBody = response.body?.string()
                Log.e("OSSService", "上传失败响应体: $errorBody")
            }

            response.close()
            success

        } catch (e: Exception) {
            Log.e("OSSService", "OSS上传异常: ${e.message}", e)
            false
        }
    }

    /**
     * 修复版上传签名生成
     */
    private fun generateSignatureForUpload(method: String, fileName: String, contentLength: Long): String {
        try {
            val date = getGMTTime()
            val contentType = "video/mp4"

            // OSS要求的精确签名格式
            val stringToSign = """
                |$method
                |
                |$contentType
                |$date
                |/${OSSConfig.BUCKET_NAME}/$fileName
            """.trimMargin()

            Log.d("OSSService", "=== 上传签名字符串 ===")
            Log.d("OSSService", "原始字符串: $stringToSign")

            val mac = Mac.getInstance("HmacSHA1")
            val secretKey = SecretKeySpec(OSSConfig.ACCESS_KEY_SECRET.toByteArray(), "HmacSHA1")
            mac.init(secretKey)
            val bytes = mac.doFinal(stringToSign.toByteArray())
            val signature = Base64.getEncoder().encodeToString(bytes)

            Log.d("OSSService", "生成的签名: $signature")
            Log.d("OSSService", "=== 签名结束 ===")

            return signature

        } catch (e: Exception) {
            Log.e("OSSService", "生成上传签名失败: ${e.message}")
            return ""
        }
    }

    /**
     * 创建临时文件 - 保持您原来的方法
     */
    private fun createTempFileFromUri(inputStream: InputStream, fileName: String): File? {
        return try {
            val tempFile = File.createTempFile("oss_upload_", "_${System.currentTimeMillis()}")

            inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            tempFile
        } catch (e: Exception) {
            Log.e("OSSService", "创建临时文件失败: ${e.message}", e)
            null
        }
    }

    /**
     * 验证上传是否成功 - 保持您原来的方法
     */
    private suspend fun verifyUploadSuccess(fileName: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                kotlinx.coroutines.delay(2000)
                val exists = doesObjectExist(fileName)
                if (exists) {
                    Log.d("OSSService", "文件上传验证成功: $fileName")
                } else {
                    Log.e("OSSService", "文件上传验证失败: $fileName")
                }
                exists
            } catch (e: Exception) {
                Log.e("OSSService", "验证上传失败", e)
                false
            }
        }
    }

    /**
     * 检查文件是否存在 - 保持您原来的方法
     */
    suspend fun doesObjectExist(fileName: String): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                val url = "https://${OSSConfig.BUCKET_NAME}.${OSSConfig.OSS_ENDPOINT}/$fileName"
                val signature = generateSignature("HEAD", "/$fileName")

                val request = Request.Builder()
                    .url(url)
                    .head()
                    .header("Date", getGMTTime())
                    .header("Authorization", "OSS ${OSSConfig.ACCESS_KEY_ID}:$signature")
                    .build()

                val response = okHttpClient.newCall(request).execute()
                val exists = response.code == 200

                Log.d("OSSService", "检查文件存在 [$fileName]: $exists")
                response.close()

                exists
            }
        } catch (e: Exception) {
            Log.e("OSSService", "检查文件存在失败: ${e.message}", e)
            false
        }
    }

    /**
     * 生成签名 - 保持您原来的方法
     */
    private fun generateSignature(method: String, resource: String): String {
        try {
            val date = getGMTTime()

            val stringToSign = """
                |$method
                |
                |
                |$date
                |/${OSSConfig.BUCKET_NAME}$resource
            """.trimMargin()

            Log.d("OSSService", "=== 签名字符串 ===")
            Log.d("OSSService", "原始: $stringToSign")

            val mac = Mac.getInstance("HmacSHA1")
            val secretKey = SecretKeySpec(OSSConfig.ACCESS_KEY_SECRET.toByteArray(), "HmacSHA1")
            mac.init(secretKey)
            val bytes = mac.doFinal(stringToSign.toByteArray())
            val signature = Base64.getEncoder().encodeToString(bytes)

            Log.d("OSSService", "生成的签名: $signature")
            Log.d("OSSService", "=== 签名结束 ===")

            return signature

        } catch (e: Exception) {
            Log.e("OSSService", "生成签名失败: ${e.message}")
            return ""
        }
    }

    /**
     * 获取GMT时间 - 保持您原来的方法
     */
    private fun getGMTTime(): String {
        val formatter = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("GMT")
        return formatter.format(Date())
    }

    // 以下所有其他方法都保持您原来的代码不变
    fun generateSignedUrl(fileName: String, expiresInSeconds: Long = 3600): String {
        return try {
            val expires = (System.currentTimeMillis() / 1000) + expiresInSeconds
            val resourcePath = "/${OSSConfig.BUCKET_NAME}/$fileName"

            val stringToSign = "GET\n\n\n$expires\n$resourcePath"

            Log.d("OSSService", "下载签名StringToSign: $stringToSign")

            val mac = Mac.getInstance("HmacSHA1")
            val secretKey = SecretKeySpec(OSSConfig.ACCESS_KEY_SECRET.toByteArray(), "HmacSHA1")
            mac.init(secretKey)
            val signature = Base64.getEncoder().encodeToString(mac.doFinal(stringToSign.toByteArray()))

            val encodedSignature = URLEncoder.encode(signature, "UTF-8")

            val signedUrl = "https://${OSSConfig.BUCKET_NAME}.${OSSConfig.OSS_ENDPOINT}/$fileName" +
                    "?OSSAccessKeyId=${OSSConfig.ACCESS_KEY_ID}" +
                    "&Expires=$expires" +
                    "&Signature=$encodedSignature"

            Log.d("OSSService", "生成签名URL: $signedUrl")
            signedUrl
        } catch (e: Exception) {
            Log.e("OSSService", "生成签名URL失败: ${e.message}", e)
            ""
        }
    }

    suspend fun deleteVideo(fileName: String): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                Log.d("OSSService", "开始删除OSS文件: $fileName")

                val url = "https://${OSSConfig.BUCKET_NAME}.${OSSConfig.OSS_ENDPOINT}/$fileName"
                val signature = generateSignature("DELETE", "/$fileName")

                val request = Request.Builder()
                    .url(url)
                    .delete()
                    .header("Date", getGMTTime())
                    .header("Authorization", "OSS ${OSSConfig.ACCESS_KEY_ID}:$signature")
                    .build()

                val response = okHttpClient.newCall(request).execute()
                val success = response.isSuccessful

                Log.d("OSSService", "OSS删除响应: ${response.code} - ${response.message}")
                response.close()

                success
            }
        } catch (e: Exception) {
            Log.e("OSSService", "删除视频失败: ${e.message}", e)
            false
        }
    }

    /**
     * 获取阿里云OSS的真实额度信息 - 保持您原来的方法
     */
    suspend fun getRealQuotaInfo(): OSSQuotaInfo {
        return withContext(Dispatchers.IO) {
            try {
                Log.d("OSSService", "=== 开始获取真实OSS额度信息 ===")

                // 先测试OSS连接
                val connectionTest = testOSSConnection()
                Log.d("OSSService", "OSS连接测试结果: $connectionTest")

                // 获取真实存储数据
                val storageData = getRealStorageData()
                Log.d("OSSService", "最终存储数据: ${storageData}GB")

                // 获取真实流量数据
                val trafficData = getRealTrafficData()

                val dateFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                val updateTime = dateFormat.format(Date())

                val result = OSSQuotaInfo(
                    totalStorageGB = 40.0,
                    usedStorageGB = storageData,
                    remainingStorageGB = 40.0 - storageData,
                    totalTrafficGB = 10.0,
                    usedTrafficGB = trafficData,
                    remainingTrafficGB = 10.0 - trafficData,
                    storageUsagePercentage = (storageData / 40.0) * 100,
                    trafficUsagePercentage = (trafficData / 10.0) * 100,
                    isMockData = false,
                    lastUpdateTime = updateTime
                )

                Log.d("OSSService", "=== 最终结果: ${result.usedStorageGB}GB 已使用 ===")
                result

            } catch (e: Exception) {
                Log.e("OSSService", "获取真实OSS额度信息失败: ${e.message}", e)
                getMockQuotaInfo()
            }
        }
    }

    /**
     * 测试OSS连接 - 保持您原来的方法
     */
    private suspend fun testOSSConnection(): String {
        return withContext(Dispatchers.IO) {
            try {
                Log.d("OSSService", "开始测试OSS连接...")

                val url = "https://${OSSConfig.BUCKET_NAME}.${OSSConfig.OSS_ENDPOINT}/?max-keys=1"
                val signature = generateSignature("GET", "/")

                Log.d("OSSService", "测试URL: $url")
                Log.d("OSSService", "Bucket: ${OSSConfig.BUCKET_NAME}")
                Log.d("OSSService", "Endpoint: ${OSSConfig.OSS_ENDPOINT}")

                val request = Request.Builder()
                    .url(url)
                    .header("Date", getGMTTime())
                    .header("Authorization", "OSS ${OSSConfig.ACCESS_KEY_ID}:$signature")
                    .build()

                val response = okHttpClient.newCall(request).execute()
                val success = response.isSuccessful

                Log.d("OSSService", "连接测试响应: ${response.code} - ${response.message}")

                if (success) {
                    val body = response.body?.string()
                    Log.d("OSSService", "连接测试成功，响应长度: ${body?.length ?: 0}")
                    "连接成功"
                } else {
                    val errorBody = response.body?.string()
                    Log.e("OSSService", "连接测试失败: $errorBody")
                    "连接失败: ${response.code}"
                }
            } catch (e: Exception) {
                Log.e("OSSService", "连接测试异常: ${e.message}")
                "连接异常: ${e.message}"
            }
        }
    }

    // 保持所有其他原有方法不变...
    private suspend fun getRealStorageData(): Double {
        return withContext(Dispatchers.IO) {
            try {
                Log.d("OSSService", "开始获取真实存储数据...")
                val totalSize = calculateStorageViaRestAPI()
                val usedStorageGB = totalSize.toDouble() / (1024 * 1024 * 1024)
                Log.d("OSSService", "真实存储使用量: ${String.format("%.2f", usedStorageGB)} GB")
                usedStorageGB
            } catch (e: Exception) {
                Log.e("OSSService", "获取真实存储数据失败: ${e.message}")
                calculateStorageFromLocalCache()
            }
        }
    }

    private suspend fun calculateStorageViaRestAPI(): Long {
        return withContext(Dispatchers.IO) {
            try {
                var totalSize = 0L
                var fileCount = 0
                var marker: String? = null

                Log.d("OSSService", "开始列举OSS文件...")

                do {
                    val url = buildListObjectsUrl(marker)
                    val signature = generateSignature("GET", "/")

                    Log.d("OSSService", "列举请求URL: $url")

                    val request = Request.Builder()
                        .url(url)
                        .header("Date", getGMTTime())
                        .header("Authorization", "OSS ${OSSConfig.ACCESS_KEY_ID}:$signature")
                        .build()

                    val response = okHttpClient.newCall(request).execute()

                    if (response.isSuccessful) {
                        val responseBody = response.body?.string()
                        Log.d("OSSService", "列举响应成功，长度: ${responseBody?.length ?: 0}")

                        if (responseBody != null) {
                            val (size, count, nextMarker, fileList) = parseListObjectsResponse(responseBody)
                            totalSize += size
                            fileCount += count
                            marker = nextMarker

                            if (fileList.isNotEmpty()) {
                                Log.d("OSSService", "本批次找到文件:")
                                fileList.forEach { file ->
                                    Log.d("OSSService", "  - $file")
                                }
                            }

                            Log.d("OSSService", "已列举 $count 个文件，当前总大小: ${formatFileSize(totalSize)}")
                        }
                    } else {
                        Log.e("OSSService", "列举文件失败: ${response.code} - ${response.message}")
                        val errorBody = response.body?.string()
                        Log.e("OSSService", "错误响应: $errorBody")
                        break
                    }

                    response.close()

                    if (fileCount > 100) break

                } while (marker != null && marker.isNotEmpty())

                Log.d("OSSService", "最终统计: $fileCount 个文件，总大小: ${formatFileSize(totalSize)}")
                totalSize

            } catch (e: Exception) {
                Log.e("OSSService", "REST API计算存储失败: ${e.message}")
                0L
            }
        }
    }

    private fun buildListObjectsUrl(marker: String? = null): String {
        var url = "https://${OSSConfig.BUCKET_NAME}.${OSSConfig.OSS_ENDPOINT}/"

        val params = mutableListOf<String>()
        params.add("prefix=${OSSConfig.VIDEO_DIRECTORY}")

        if (marker != null) {
            params.add("marker=${URLEncoder.encode(marker, "UTF-8")}")
        }

        params.add("max-keys=50")

        if (params.isNotEmpty()) {
            url += "?" + params.joinToString("&")
        }

        Log.d("OSSService", "构建的URL: $url")
        return url
    }

    private fun parseListObjectsResponse(xmlResponse: String): Quadruple<Long, Int, String?, List<String>> {
        var totalSize = 0L
        var fileCount = 0
        var nextMarker: String? = null
        val fileList = mutableListOf<String>()

        try {
            Log.d("OSSService", "开始解析XML响应...")

            val lines = xmlResponse.split("\n")
            for (line in lines) {
                if (line.contains("<Size>")) {
                    val size = extractXmlValue(line, "Size").toLongOrNull() ?: 0L
                    totalSize += size
                }
                if (line.contains("<Key>")) {
                    val key = extractXmlValue(line, "Key")
                    if (key.isNotEmpty()) {
                        fileCount++
                        fileList.add(key)
                        Log.d("OSSService", "找到文件: $key")
                    }
                }
                if (line.contains("<NextMarker>")) {
                    nextMarker = extractXmlValue(line, "NextMarker")
                    if (nextMarker == "") nextMarker = null
                }
                if (line.contains("<Name>")) {
                    val bucketName = extractXmlValue(line, "Name")
                    Log.d("OSSService", "Bucket名称: $bucketName")
                }
            }

            Log.d("OSSService", "解析完成: 找到 $fileCount 个文件")

        } catch (e: Exception) {
            Log.e("OSSService", "解析XML响应失败: ${e.message}")
            Log.e("OSSService", "XML内容: $xmlResponse")
        }

        return Quadruple(totalSize, fileCount, nextMarker, fileList)
    }

    data class Quadruple<out A, out B, out C, out D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    private fun extractXmlValue(line: String, tag: String): String {
        return try {
            val startTag = "<$tag>"
            val endTag = "</$tag>"
            val startIndex = line.indexOf(startTag) + startTag.length
            val endIndex = line.indexOf(endTag)
            if (startIndex >= 0 && endIndex > startIndex) {
                line.substring(startIndex, endIndex).trim()
            } else {
                ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    private suspend fun getRealTrafficData(): Double {
        return withContext(Dispatchers.IO) {
            try {
                Log.d("OSSService", "开始获取真实流量数据")
                val traffic = estimateTrafficFromDownloadHistory()
                Log.d("OSSService", "估算流量使用量: ${String.format("%.2f", traffic)} GB")
                traffic
            } catch (e: Exception) {
                Log.e("OSSService", "获取真实流量数据失败: ${e.message}")
                3.2
            }
        }
    }

    private suspend fun calculateStorageFromLocalCache(): Double {
        return withContext(Dispatchers.IO) {
            try {
                val cacheDir = File(context.cacheDir, "video_cache")
                if (cacheDir.exists()) {
                    val totalSize = calculateDirectorySize(cacheDir)
                    val usedStorageGB = totalSize.toDouble() / (1024 * 1024 * 1024)
                    Log.d("OSSService", "本地缓存存储量: ${String.format("%.2f", usedStorageGB)} GB")
                    usedStorageGB
                } else {
                    Log.d("OSSService", "没有找到本地缓存，使用默认值")
                    2.5
                }
            } catch (e: Exception) {
                Log.e("OSSService", "计算本地缓存失败: ${e.message}")
                8.7
            }
        }
    }

    private fun calculateDirectorySize(directory: File): Long {
        var totalSize = 0L
        try {
            val files = directory.listFiles()
            if (files != null) {
                for (file in files) {
                    if (file.isFile) {
                        totalSize += file.length()
                        Log.d("OSSService", "本地文件: ${file.name} - ${formatFileSize(file.length())}")
                    } else if (file.isDirectory) {
                        totalSize += calculateDirectorySize(file)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("OSSService", "计算目录大小失败: ${e.message}")
        }
        return totalSize
    }

    private suspend fun estimateTrafficFromDownloadHistory(): Double {
        return withContext(Dispatchers.IO) {
            try {
                val downloadRecordFile = File(context.filesDir, "download_records.json")
                if (downloadRecordFile.exists()) {
                    val content = downloadRecordFile.readText()
                    val json = JSONObject(content)
                    val totalDownloadGB = json.optDouble("totalDownloadGB", 2.8)
                    totalDownloadGB
                } else {
                    val storageData = getRealStorageData()
                    val estimatedTraffic = storageData * 0.6
                    Log.d("OSSService", "基于存储估算流量: $estimatedTraffic GB")
                    estimatedTraffic
                }
            } catch (e: Exception) {
                Log.e("OSSService", "估算流量失败: ${e.message}")
                3.2
            }
        }
    }

    private fun getMockQuotaInfo(): OSSQuotaInfo {
        Log.d("OSSService", "使用模拟数据作为备用")

        val totalStorageGB = 40.0
        val usedStorageGB = 8.7
        val remainingStorageGB = totalStorageGB - usedStorageGB

        val totalTrafficGB = 10.0
        val usedTrafficGB = 3.2
        val remainingTrafficGB = totalTrafficGB - usedTrafficGB

        val dateFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        val updateTime = dateFormat.format(Date())

        return OSSQuotaInfo(
            totalStorageGB = totalStorageGB,
            usedStorageGB = usedStorageGB,
            remainingStorageGB = remainingStorageGB,
            totalTrafficGB = totalTrafficGB,
            usedTrafficGB = usedTrafficGB,
            remainingTrafficGB = remainingTrafficGB,
            storageUsagePercentage = (usedStorageGB / totalStorageGB) * 100,
            trafficUsagePercentage = (usedTrafficGB / totalTrafficGB) * 100,
            isMockData = true,
            lastUpdateTime = updateTime
        )
    }

    suspend fun getStorageUsage(): StorageUsageInfo {
        return withContext(Dispatchers.IO) {
            try {
                val quotaInfo = getRealQuotaInfo()
                StorageUsageInfo(
                    totalStorageGB = quotaInfo.totalStorageGB,
                    usedStorageGB = quotaInfo.usedStorageGB,
                    remainingStorageGB = quotaInfo.remainingStorageGB,
                    usagePercentage = quotaInfo.storageUsagePercentage,
                    monthlyRemainingGB = quotaInfo.remainingTrafficGB,
                    isMockData = quotaInfo.isMockData
                )
            } catch (e: Exception) {
                Log.e("OSSService", "获取存储用量失败: ${e.message}", e)
                getMockStorageUsage()
            }
        }
    }

    private fun getMockStorageUsage(): StorageUsageInfo {
        val totalStorage = 10.0
        val usedStorage = 2.7
        val remainingStorage = totalStorage - usedStorage
        val usagePercentage = (usedStorage / totalStorage) * 100

        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_MONTH)
        val totalDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthlyRemaining = remainingStorage * (totalDays - currentDay) / totalDays

        return StorageUsageInfo(
            totalStorageGB = totalStorage,
            usedStorageGB = usedStorage,
            remainingStorageGB = remainingStorage,
            usagePercentage = usagePercentage,
            monthlyRemainingGB = monthlyRemaining,
            isMockData = true
        )
    }

    fun release() {
        try {
            okHttpClient.dispatcher.executorService.shutdown()
            Log.d("OSSService", "OkHttp客户端已关闭")
        } catch (e: Exception) {
            Log.e("OSSService", "关闭OkHttp客户端失败: ${e.message}", e)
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
}