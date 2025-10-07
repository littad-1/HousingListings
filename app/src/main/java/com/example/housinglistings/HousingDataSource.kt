package com.example.housinglistings

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
// 🟢 新增导入
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object HousingDataSource {
    private const val PREFS_NAME = "housing_data"
    private const val KEY_HOUSING_LIST = "housing_list"

    private lateinit var sharedPreferences: SharedPreferences
    private val housingList = mutableListOf<Housing>()

    // 初始化方法，需要在 Application 或 MainActivity 中调用
    fun init(context: Context) {
        sharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadData()
    }

    private fun loadData() {
        val json = sharedPreferences.getString(KEY_HOUSING_LIST, null)
        if (!json.isNullOrEmpty()) {
            try {
                val jsonArray = JSONArray(json)
                housingList.clear()

                for (i in 0 until jsonArray.length()) {
                    val jsonObject = jsonArray.getJSONObject(i)
                    val housing = Housing(
                        id = jsonObject.getString("id"),
                        address = jsonObject.getString("address"),
                        floor = jsonObject.getString("floor"),
                        area = jsonObject.getString("area"),
                        price = jsonObject.getString("price"),
                        priceUnit = jsonObject.getString("priceUnit"),
                        phone = jsonObject.getString("phone"),
                        description = jsonObject.getString("description"),
                        imageUris = jsonArrayToStringList(jsonObject.getJSONArray("imageUris")),
                        isDraft = jsonObject.getBoolean("isDraft"),
                        buildingNumber = if (jsonObject.has("buildingNumber")) jsonObject.getString("buildingNumber") else "",
                        propertyType = if (jsonObject.has("propertyType")) jsonObject.getString("propertyType") else "",
                        createdDate = if (jsonObject.has("createdDate")) jsonObject.getString("createdDate") else getCurrentDateTime(),
                        lastModifiedDate = if (jsonObject.has("lastModifiedDate")) jsonObject.getString("lastModifiedDate") else getCurrentDateTime(),
                        videoUrl = if (jsonObject.has("videoUrl")) jsonObject.getString("videoUrl") else "",
                        videoThumbnail = if (jsonObject.has("videoThumbnail")) jsonObject.getString("videoThumbnail") else "",
                        videoDescription = if (jsonObject.has("videoDescription")) jsonObject.getString("videoDescription") else ""
                    )
                    housingList.add(housing)
                }
                Log.d("HousingDataSource", "数据加载成功，共 ${housingList.size} 条房源")
            } catch (e: Exception) {
                Log.e("HousingDataSource", "数据加载失败: ${e.message}")
                housingList.clear()
            }
        } else {
            Log.d("HousingDataSource", "没有保存的数据")
        }
    }

    private fun getCurrentDateTime(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
    }

    private fun saveData() {
        try {
            val jsonArray = JSONArray()
            for (housing in housingList) {
                val jsonObject = JSONObject().apply {
                    put("id", housing.id)
                    put("address", housing.address)
                    put("floor", housing.floor)
                    put("area", housing.area)
                    put("price", housing.price)
                    put("priceUnit", housing.priceUnit)
                    put("phone", housing.phone)
                    put("description", housing.description)
                    put("imageUris", JSONArray(housing.imageUris))
                    put("isDraft", housing.isDraft)
                    put("buildingNumber", housing.buildingNumber)
                    put("propertyType", housing.propertyType)
                    put("createdDate", housing.createdDate)
                    put("lastModifiedDate", housing.lastModifiedDate)
                    put("videoUrl", housing.videoUrl)
                    put("videoThumbnail", housing.videoThumbnail)
                    put("videoDescription", housing.videoDescription)
                }
                jsonArray.put(jsonObject)
                Log.d("HousingDataSource", "保存房源: 地址=${housing.address}, 视频URL=${housing.videoUrl}")
            }
            sharedPreferences.edit().putString(KEY_HOUSING_LIST, jsonArray.toString()).apply()
            Log.d("HousingDataSource", "数据保存成功，共 ${housingList.size} 条房源")
        } catch (e: Exception) {
            Log.e("HousingDataSource", "数据保存失败: ${e.message}")
        }
    }

    private fun jsonArrayToStringList(jsonArray: JSONArray): List<String> {
        val list = mutableListOf<String>()
        for (i in 0 until jsonArray.length()) {
            list.add(jsonArray.getString(i))
        }
        return list
    }

    fun addHousing(housing: Housing) {
        housingList.add(housing)
        saveData()
        Log.d("HousingDataSource", "添加房源: ${housing.address}, 视频URL: ${housing.videoUrl}")
    }

    fun getAllHousing(): List<Housing> {
        return housingList.toList()
    }

    fun getDrafts(): List<Housing> {
        return housingList.filter { it.isDraft }
    }

    fun getPublishedHousing(): List<Housing> {
        return housingList.filter { !it.isDraft }
    }

    fun getHousingByPropertyType(propertyType: String): List<Housing> {
        return housingList.filter { it.propertyType == propertyType }
    }

    fun deleteHousing(housing: Housing, context: Context? = null) {
        val iterator = housingList.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().id == housing.id) {
                iterator.remove()
                Log.d("HousingDataSource", "房源删除成功: ${housing.address}")

                context?.let {
                    deleteOSSVideoFile(housing, it)
                    deleteLocalVideoCache(housing, it)
                }
                break
            }
        }
        saveData()
    }

    private fun deleteOSSVideoFile(housing: Housing, context: Context) {
        if (!housing.hasVideo()) {
            Log.d("HousingDataSource", "房源没有视频，跳过OSS删除")
            return
        }

        val fileName = extractFileNameFromUrl(housing.videoUrl)
        if (fileName.isEmpty()) {
            Log.e("HousingDataSource", "无法从URL提取文件名: ${housing.videoUrl}")
            return
        }

        Log.d("HousingDataSource", "开始删除OSS视频文件: $fileName")

        GlobalScope.launch {
            try {
                val ossService = OSSService(context)
                val success = ossService.deleteVideo(fileName)

                if (success) {
                    Log.d("HousingDataSource", "✅ OSS视频文件删除成功: $fileName")
                } else {
                    Log.e("HousingDataSource", "❌ OSS视频文件删除失败: $fileName")
                }
            } catch (e: Exception) {
                Log.e("HousingDataSource", "❌ 删除OSS视频异常: ${e.message}", e)
            }
        }
    }

    private fun deleteLocalVideoCache(housing: Housing, context: Context) {
        if (!housing.hasVideo()) {
            return
        }

        try {
            val videoCacheManager = VideoCacheManager(context)
            val success = videoCacheManager.deleteLocalVideoCache(housing.videoUrl)

            if (success) {
                Log.d("HousingDataSource", "✅ 本地视频缓存删除成功")
            } else {
                Log.d("HousingDataSource", "本地视频缓存删除失败或文件不存在")
            }
        } catch (e: Exception) {
            Log.e("HousingDataSource", "删除本地视频缓存异常: ${e.message}", e)
        }
    }

    private fun extractFileNameFromUrl(videoUrl: String): String {
        return try {
            if (videoUrl.contains(OSSConfig.BUCKET_NAME)) {
                if (videoUrl.contains("/${OSSConfig.BUCKET_NAME}/")) {
                    videoUrl.substringAfter("/${OSSConfig.BUCKET_NAME}/")
                } else {
                    videoUrl.substringAfter("${OSSConfig.BUCKET_NAME}.oss-${OSSConfig.REGION}.aliyuncs.com/")
                }
            } else {
                videoUrl.substringAfterLast("/")
            }
        } catch (e: Exception) {
            Log.e("HousingDataSource", "提取文件名失败", e)
            ""
        }
    }

    fun updateHousing(updatedHousing: Housing) {
        val index = housingList.indexOfFirst { it.id == updatedHousing.id }
        if (index != -1) {
            housingList[index] = updatedHousing
            saveData()
            Log.d("HousingDataSource", "更新房源: ${updatedHousing.address}, 视频URL: ${updatedHousing.videoUrl}")
        }
    }

    fun getHousingById(id: String): Housing? {
        return housingList.find { it.id == id }
    }

    fun clearAllData() {
        housingList.clear()
        sharedPreferences.edit().remove(KEY_HOUSING_LIST).apply()
        Log.d("HousingDataSource", "清空所有数据")
    }

    // 🟢 修复：批量删除本地视频缓存
    fun clearAllVideoCache(context: Context, callback: (Boolean) -> Unit) {
        GlobalScope.launch {
            try {
                val videoCacheManager = VideoCacheManager(context)
                var successCount = 0
                var totalCount = 0

                housingList.forEach { housing ->
                    if (housing.hasVideo()) {
                        totalCount++
                        if (videoCacheManager.deleteLocalVideoCache(housing.videoUrl)) {
                            successCount++
                        }
                    }
                }

                val success = successCount == totalCount
                Log.d("HousingDataSource", "批量删除本地视频缓存: $successCount/$totalCount 成功")

                withContext(Dispatchers.Main) {
                    callback(success)
                }
            } catch (e: Exception) {
                Log.e("HousingDataSource", "批量删除本地视频缓存异常: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    callback(false)
                }
            }
        }
    }

    // 🟢 修复：获取所有视频缓存大小
    fun getTotalVideoCacheSize(context: Context, callback: (Long) -> Unit) {
        GlobalScope.launch {
            try {
                val videoCacheManager = VideoCacheManager(context)
                val cacheSize = videoCacheManager.getCacheSize()

                withContext(Dispatchers.Main) {
                    callback(cacheSize)
                }
            } catch (e: Exception) {
                Log.e("HousingDataSource", "获取视频缓存大小异常: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    callback(0L)
                }
            }
        }
    }

    fun deleteVideoByHousingId(housingId: String, context: Context) {
        val housing = getHousingById(housingId)
        housing?.let {
            if (it.hasVideo()) {
                deleteOSSVideoFile(it, context)
                deleteLocalVideoCache(it, context)
                Log.d("HousingDataSource", "删除房源ID $housingId 的相关视频")
            }
        }
    }
}