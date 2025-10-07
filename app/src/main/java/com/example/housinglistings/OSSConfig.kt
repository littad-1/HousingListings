object OSSConfig {
    // 阿里云OSS配置
    const val OSS_ENDPOINT = "oss-cn-hangzhou.aliyuncs.com"
    const val BUCKET_NAME = "housing-app-videos"
    const val ACCESS_KEY_ID = " "
    const val ACCESS_KEY_SECRET = " "
    const val REGION = "cn-hangzhou"
    const val VIDEO_DIRECTORY = "housing-videos/"

    // 生成唯一的视频文件名
    fun generateVideoFileName(housingId: String? = null): String {
        val timestamp = System.currentTimeMillis()
        val randomSuffix = (1000..9999).random()
        return if (housingId != null) {
            "${VIDEO_DIRECTORY}housing_${housingId}_${timestamp}_${randomSuffix}.mp4"
        } else {
            "${VIDEO_DIRECTORY}housing_${timestamp}_${randomSuffix}.mp4"
        }
    }

    // 获取完整的OSS文件URL
    fun getVideoFileUrl(fileName: String): String {
        return "https://$BUCKET_NAME.oss-$REGION.aliyuncs.com/$fileName"
    }
}