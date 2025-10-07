package com.example.housinglistings

import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class AddHousingActivity : AppCompatActivity() {

    private lateinit var etAddress: EditText
    private lateinit var etBuildingNumber: EditText
    private lateinit var etFloor: EditText
    private lateinit var etArea: EditText
    private lateinit var etPrice: EditText
    private lateinit var spPriceUnit: Spinner
    private lateinit var spPropertyType: Spinner
    private lateinit var etPhone: EditText
    private lateinit var etDescription: EditText
    private lateinit var btnAddPictures: Button
    private lateinit var btnSave: Button
    private lateinit var btnSaveDraft: Button
    private lateinit var btnShare: Button
    private lateinit var rvImageList: RecyclerView

    // 🟢 新增视频相关变量
    private lateinit var btnAddVideo: Button
    private lateinit var videoPreviewLayout: LinearLayout
    private lateinit var videoThumbnail: ImageView
    private lateinit var videoInfoText: TextView
    private lateinit var btnRemoveVideo: Button
    private var selectedVideoUri: Uri? = null
    private var videoFile: File? = null

    // 🟢 修改：使用OSS服务
    private lateinit var ossService: OSSService
    private lateinit var progressDialog: ProgressDialog

    private val imageUris = mutableListOf<Uri>()
    private lateinit var imageAdapter: ImageAdapter
    private lateinit var priceUnits: Array<String>
    private lateinit var propertyTypes: Array<String>

    // 添加编辑模式相关变量
    private var isEditMode = false
    private var editingHousing: Housing? = null
    private var originalImageUris = mutableListOf<String>()

    // 新增：控制监听器的标志
    private var isDataLoading = false

    // 修改：使用多图选择器
    private val multipleImagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri>? ->
        Log.d("AddHousingActivity", "多图选择回调，uri数量: ${uris?.size ?: 0}")
        uris?.let { selectedUris ->
            if (selectedUris.isNotEmpty()) {
                Log.d("AddHousingActivity", "添加 ${selectedUris.size} 张图片")

                // 添加所有选中的图片
                selectedUris.forEach { uri ->
                    imageAdapter.addImage(uri)
                }

                // 显示RecyclerView
                rvImageList.visibility = View.VISIBLE
                Log.d("AddHousingActivity", "添加后itemCount: ${imageAdapter.itemCount}")

                // 滚动到最后
                rvImageList.post {
                    rvImageList.smoothScrollToPosition(imageAdapter.itemCount - 1)
                }

                Toast.makeText(this, "成功添加 ${selectedUris.size} 张图片", Toast.LENGTH_SHORT).show()
            } else {
                Log.d("AddHousingActivity", "没有选择图片")
            }
        } ?: run {
            Log.d("AddHousingActivity", "图片选择返回null")
        }
    }

    // 保留单图选择器作为备选（如果需要的话）
    private val singleImagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        Log.d("AddHousingActivity", "单图选择回调，uri: $uri")
        uri?.let {
            Log.d("AddHousingActivity", "添加图片: $it")
            imageAdapter.addImage(it)

            // 显示RecyclerView
            rvImageList.visibility = View.VISIBLE
            Log.d("AddHousingActivity", "添加后itemCount: ${imageAdapter.itemCount}")

            // 滚动到最后
            rvImageList.post {
                rvImageList.smoothScrollToPosition(imageAdapter.itemCount - 1)
            }
        } ?: run {
            Log.d("AddHousingActivity", "图片选择返回null")
        }
    }

    // 🟢 新增视频选择启动器
    private val videoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        Log.d("AddHousingActivity", "视频选择回调，uri: $uri")
        uri?.let {
            handleVideoSelection(it)
        } ?: run {
            Log.d("AddHousingActivity", "视频选择返回null")
        }
    }

    // 🟢 新增视频拍摄启动器（可选功能）
    private val videoCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { success: Boolean ->
        if (success) {
            selectedVideoUri?.let { handleVideoSelection(it) }
        } else {
            Toast.makeText(this, "视频拍摄取消或失败", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveImageToInternalStorage(uri: Uri): String {
        return try {
            // 获取输入流
            val inputStream = contentResolver.openInputStream(uri)
            // 创建唯一文件名
            val fileName = "housing_image_${System.currentTimeMillis()}.jpg"
            // 打开应用内部存储的文件输出流
            val outputStream = openFileOutput(fileName, MODE_PRIVATE)

            // 复制文件
            inputStream?.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }

            // 返回内部文件路径
            return filesDir.absolutePath + "/" + fileName
        } catch (e: Exception) {
            Log.e("AddHousingActivity", "保存图片失败: ${e.message}")
            // 如果保存失败，返回原始URI字符串作为备用
            uri.toString()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_housing)

        Log.d("AddHousingActivity", "Activity创建")

        try {
            // 🟢 修改：初始化OSS服务
            ossService = OSSService(this)

            // 初始化进度对话框
            progressDialog = ProgressDialog(this).apply {
                setMessage("视频上传中...")
                setCancelable(false)
            }

            // 检查是否是编辑模式
            checkEditMode()

            initViews()
            setupImageAdapter()
            setClickListeners()
            updateShareButtonVisibility()

            Log.d("AddHousingActivity", "初始化完成，编辑模式: $isEditMode")
        } catch (e: Exception) {
            Log.e("AddHousingActivity", "初始化失败: ${e.message}", e)
            Toast.makeText(this, "页面初始化失败: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun checkEditMode() {
        isEditMode = intent.getBooleanExtra("IS_EDIT_MODE", false)

        // 修复 getSerializableExtra 调用
        @Suppress("DEPRECATION")
        editingHousing = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("EDIT_HOUSING", Housing::class.java)
        } else {
            intent.getSerializableExtra("EDIT_HOUSING") as? Housing
        }

        if (isEditMode && editingHousing != null) {
            Log.d("AddHousingActivity", "进入编辑模式: ${editingHousing?.debugInfo()}")
            originalImageUris.addAll(editingHousing?.imageUris ?: emptyList())
        } else {
            Log.d("AddHousingActivity", "进入新增模式")
        }
    }

    private fun initViews() {
        etAddress = findViewById(R.id.etAddress)
        etBuildingNumber = findViewById(R.id.etBuildingNumber)
        etFloor = findViewById(R.id.etFloor)
        etArea = findViewById(R.id.etArea)
        etPrice = findViewById(R.id.etPrice)
        spPriceUnit = findViewById(R.id.spPriceUnit)
        spPropertyType = findViewById(R.id.spPropertyType)
        etPhone = findViewById(R.id.etPhone)
        etDescription = findViewById(R.id.etDescription)
        btnAddPictures = findViewById(R.id.btnAddPictures)
        btnSave = findViewById(R.id.btnSave)
        btnSaveDraft = findViewById(R.id.btnSaveDraft)
        btnShare = findViewById(R.id.btnShare)
        rvImageList = findViewById(R.id.rvImageList)

        // 🟢 新增视频相关视图初始化
        btnAddVideo = findViewById(R.id.btnAddVideo)
        videoPreviewLayout = findViewById(R.id.videoPreviewLayout)
        videoThumbnail = findViewById(R.id.videoThumbnail)
        videoInfoText = findViewById(R.id.videoInfoText)
        btnRemoveVideo = findViewById(R.id.btnRemoveVideo)

        Log.d("AddHousingActivity", "视图初始化完成")

        // 先设置下拉框（只调用一次！）
        setupPriceUnitSpinner()
        setupPropertyTypeSpinner()

        // 然后如果是编辑模式，填充数据
        if (isEditMode && editingHousing != null) {
            populateFormData()
        }
    }

    private fun populateFormData() {
        editingHousing?.let { housing ->
            Log.d("AddHousingActivity", "填充表单数据 - 房源类型: ${housing.propertyType}, 价格单位: ${housing.priceUnit}")

            // 设置数据加载标志
            isDataLoading = true

            etAddress.setText(housing.address)
            etBuildingNumber.setText(housing.buildingNumber)
            etFloor.setText(housing.floor)
            etArea.setText(housing.area)
            etPrice.setText(housing.price)
            etPhone.setText(housing.phone)
            etDescription.setText(housing.description)

            // 🟢 修复：填充视频数据
            if (housing.hasVideo()) {
                selectedVideoUri = Uri.parse(housing.videoUrl)
                showVideoPreviewForExisting(housing)
                Log.d("AddHousingActivity", "设置现有视频URL: ${housing.videoUrl}")
            } else {
                selectedVideoUri = null
                videoPreviewLayout.visibility = View.GONE
                btnAddVideo.visibility = View.VISIBLE
                Log.d("AddHousingActivity", "房源没有视频")
            }

            // 先设置价格单位（避免被房源类型监听器覆盖）
            val unitIndex = priceUnits.indexOf(housing.priceUnit)
            if (unitIndex != -1) {
                spPriceUnit.setSelection(unitIndex)
                Log.d("AddHousingActivity", "设置价格单位索引: $unitIndex, 值: ${housing.priceUnit}")
            } else {
                spPriceUnit.setSelection(0)
                Log.d("AddHousingActivity", "价格单位未找到，使用默认值")
            }

            // 然后设置房源类型
            val propertyTypeIndex = when (housing.propertyType) {
                "rent" -> 1
                "secondhand" -> 2
                else -> 0
            }
            spPropertyType.setSelection(propertyTypeIndex)
            Log.d("AddHousingActivity", "设置房源类型索引: $propertyTypeIndex, 值: ${housing.propertyType}")

            // 处理图片显示
            housing.imageUris.forEach { imagePath ->
                try {
                    val uri = if (imagePath.startsWith("/")) {
                        Uri.fromFile(java.io.File(imagePath))
                    } else {
                        Uri.parse(imagePath)
                    }
                    imageUris.add(uri)
                } catch (e: Exception) {
                    Log.e("AddHousingActivity", "转换图片URI失败: $imagePath", e)
                }
            }

            if (imageUris.isNotEmpty()) {
                rvImageList.visibility = View.VISIBLE
            }

            // 数据加载完成，启用监听器
            isDataLoading = false

            Log.d("AddHousingActivity", "表单数据填充完成，视频状态: ${housing.hasVideo()}")
        }
    }

    // 🟢 新增：为现有房源显示视频预览
    private fun showVideoPreviewForExisting(housing: Housing) {
        videoPreviewLayout.visibility = View.VISIBLE
        videoThumbnail.setImageResource(android.R.drawable.ic_media_play)
        videoInfoText.text = "已上传视频\n点击详情页查看"
        btnAddVideo.visibility = View.GONE
    }

    private fun setupPriceUnitSpinner() {
        // 检查是否已经设置过适配器，避免重复设置
        if (spPriceUnit.adapter != null) {
            Log.d("AddHousingActivity", "价格单位下拉框已初始化，跳过重复设置")
            return
        }

        priceUnits = arrayOf("元/月", "元/年", "万元/月", "万元/年", "元", "万元", "其他")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, priceUnits)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spPriceUnit.adapter = adapter
        Log.d("AddHousingActivity", "价格单位下拉框设置完成")
    }

    private fun setupPropertyTypeSpinner() {
        // 检查是否已经设置过适配器，避免重复设置
        if (spPropertyType.adapter != null) {
            Log.d("AddHousingActivity", "房源类型下拉框已初始化，跳过重复设置")
            return
        }

        propertyTypes = arrayOf("空白", "租房", "二手房")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, propertyTypes)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spPropertyType.adapter = adapter

        // 设置房源类型选择监听器
        spPropertyType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                // 数据加载过程中不执行自动绑定
                if (isDataLoading) {
                    Log.d("AddHousingActivity", "数据加载中，跳过自动绑定")
                    return
                }

                // 用户主动选择时才自动绑定价格单位
                when (position) {
                    1 -> { // 租房
                        setPriceUnit("元/月")
                        Log.d("AddHousingActivity", "自动绑定：租房 -> 元/月")
                    }
                    2 -> { // 二手房
                        setPriceUnit("万元")
                        Log.d("AddHousingActivity", "自动绑定：二手房 -> 万元")
                    }
                    // 空白不做自动设置
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                // 什么都不做
            }
        }

        Log.d("AddHousingActivity", "房源类型下拉框设置完成")
    }

    // 新增辅助方法：设置价格单位
    private fun setPriceUnit(unit: String) {
        val unitIndex = priceUnits.indexOf(unit)
        if (unitIndex != -1) {
            spPriceUnit.setSelection(unitIndex)
            Log.d("AddHousingActivity", "设置价格单位: $unit")
        } else {
            Log.d("AddHousingActivity", "价格单位未找到: $unit")
        }
    }

    private fun setupImageAdapter() {
        // 设置水平布局管理器
        val layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvImageList.layoutManager = layoutManager

        imageAdapter = ImageAdapter(
            imageUris,
            onImageClick = { uri ->
                Log.d("AddHousingActivity", "图片被点击: $uri")
                showImagePreview(uri)
            },
            onDeleteClick = { uri ->
                Log.d("AddHousingActivity", "删除图片: $uri")
                confirmDeleteImage(uri)
            }
        )
        rvImageList.adapter = imageAdapter

        Log.d("AddHousingActivity", "ImageAdapter初始化完成，itemCount: ${imageAdapter.itemCount}")
    }

    private fun setClickListeners() {
        btnAddPictures.setOnClickListener {
            Log.d("AddHousingActivity", "点击添加图片按钮")
            showImageSelectionDialog()
        }

        btnSaveDraft.setOnClickListener {
            Log.d("AddHousingActivity", "点击保存草稿按钮")
            saveHousing(isDraft = true)
        }

        btnSave.setOnClickListener {
            Log.d("AddHousingActivity", "点击正式保存按钮")
            saveHousing(isDraft = false)
        }

        btnShare.setOnClickListener {
            Log.d("AddHousingActivity", "点击分享按钮")
            shareHousingInfo()
        }

        // 🟢 新增视频按钮监听
        btnAddVideo.setOnClickListener {
            Log.d("AddHousingActivity", "点击添加视频按钮")
            showVideoSelectionDialog()
        }

        btnRemoveVideo.setOnClickListener {
            Log.d("AddHousingActivity", "点击移除视频按钮")
            removeSelectedVideo()
        }
    }

    // 🟢 新增：显示视频选择方式对话框
    private fun showVideoSelectionDialog() {
        val options = arrayOf("从相册选择视频", "拍摄视频")

        AlertDialog.Builder(this)
            .setTitle("选择视频")
            .setItems(options) { dialog, which ->
                when (which) {
                    0 -> selectVideoFromGallery()
                    1 -> captureVideoWithCamera()
                }
                dialog.dismiss()
            }
            .setNegativeButton("取消") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    // 🟢 新增：从相册选择视频
    private fun selectVideoFromGallery() {
        videoPickerLauncher.launch("video/*")
    }

    // 🟢 新增：拍摄视频（可选功能）
    private fun captureVideoWithCamera() {
        try {
            // 创建临时文件来存储拍摄的视频
            videoFile = File.createTempFile(
                "housing_video_${System.currentTimeMillis()}",
                ".mp4",
                externalCacheDir
            )
            selectedVideoUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                videoFile!!
            )

            videoCaptureLauncher.launch(selectedVideoUri)
        } catch (e: Exception) {
            Log.e("AddHousingActivity", "拍摄视频失败: ${e.message}", e)
            Toast.makeText(this, "拍摄视频失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // 🟢 新增：处理视频选择
    private fun handleVideoSelection(videoUri: Uri) {
        Log.d("AddHousingActivity", "处理视频选择: $videoUri")

        try {
            selectedVideoUri = videoUri

            // 获取视频信息
            val videoInfo = getVideoInfo(videoUri)

            // 生成视频缩略图
            val thumbnail = createVideoThumbnail(videoUri)

            // 显示视频预览
            showVideoPreview(thumbnail, videoInfo)

            Toast.makeText(this, "视频选择成功", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Log.e("AddHousingActivity", "处理视频失败: ${e.message}", e)
            Toast.makeText(this, "处理视频失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // 🟢 新增：获取视频信息
    private fun getVideoInfo(videoUri: Uri): String {
        return try {
            val cursor = contentResolver.query(videoUri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val sizeIndex = it.getColumnIndex(OpenableColumns.SIZE)
                    val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)

                    val size = it.getLong(sizeIndex)
                    val name = it.getString(nameIndex)

                    val sizeMB = String.format("%.2f", size / (1024.0 * 1024.0))
                    "名称: ${name ?: "未命名"}\n大小: ${sizeMB}MB"
                } else {
                    "视频信息获取失败"
                }
            } ?: "无法获取视频信息"
        } catch (e: Exception) {
            Log.e("AddHousingActivity", "获取视频信息失败: ${e.message}")
            "视频信息获取失败"
        }
    }

    // 🟢 新增：创建视频缩略图
    private fun createVideoThumbnail(videoUri: Uri): Bitmap? {
        return try {
            val mediaMetadataRetriever = MediaMetadataRetriever()
            mediaMetadataRetriever.setDataSource(this, videoUri)
            val bitmap = mediaMetadataRetriever.getFrameAtTime(1000000) // 1秒处的帧

            mediaMetadataRetriever.release()
            bitmap
        } catch (e: Exception) {
            Log.e("AddHousingActivity", "生成视频缩略图失败: ${e.message}")
            null
        }
    }

    // 🟢 新增：显示视频预览
    private fun showVideoPreview(thumbnail: Bitmap?, videoInfo: String) {
        // 显示预览布局
        videoPreviewLayout.visibility = View.VISIBLE

        // 设置缩略图
        thumbnail?.let {
            videoThumbnail.setImageBitmap(it)
        } ?: run {
            videoThumbnail.setImageResource(android.R.drawable.ic_media_play)
        }

        // 设置视频信息
        videoInfoText.text = videoInfo

        // 隐藏添加视频按钮
        btnAddVideo.visibility = View.GONE
    }

    // 🟢 新增：移除选择的视频
    private fun removeSelectedVideo() {
        selectedVideoUri = null
        videoFile = null

        // 隐藏预览布局
        videoPreviewLayout.visibility = View.GONE

        // 显示添加视频按钮
        btnAddVideo.visibility = View.VISIBLE

        Toast.makeText(this, "视频已移除", Toast.LENGTH_SHORT).show()
    }

    // 新增：显示图片选择方式对话框
    private fun showImageSelectionDialog() {
        val options = arrayOf("选择单张图片", "选择多张图片")

        AlertDialog.Builder(this)
            .setTitle("选择图片")
            .setItems(options) { dialog, which ->
                when (which) {
                    0 -> selectSingleImage()
                    1 -> selectMultipleImages()
                }
                dialog.dismiss()
            }
            .setNegativeButton("取消") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    // 新增：选择单张图片
    private fun selectSingleImage() {
        singleImagePickerLauncher.launch("image/*")
    }

    // 新增：选择多张图片
    private fun selectMultipleImages() {
        multipleImagePickerLauncher.launch("image/*")
    }

    /**
     * 更新分享按钮的可见性
     * 只有已保存的正式房源（非草稿）才能分享
     */
    private fun updateShareButtonVisibility() {
        if (isEditMode && editingHousing != null && !editingHousing!!.isDraft) {
            btnShare.visibility = View.VISIBLE
            Log.d("AddHousingActivity", "显示分享按钮")
        } else {
            btnShare.visibility = View.GONE
            Log.d("AddHousingActivity", "隐藏分享按钮")
        }
    }

    /**
     * 分享房源信息（排除电话号码）
     */
    private fun shareHousingInfo() {
        val housing = if (isEditMode && editingHousing != null) {
            editingHousing!!
        } else {
            // 如果是新增模式，使用当前表单数据创建临时房源对象用于分享
            createHousingFromForm()
        }

        // 构建分享内容（排除电话号码）
        val shareContent = buildShareContent(housing)

        // 创建分享Intent
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareContent)
            putExtra(Intent.EXTRA_SUBJECT, "房源分享：${housing.address}")
        }

        // 启动分享对话框
        startActivity(Intent.createChooser(shareIntent, "分享房源信息"))

        Log.d("AddHousingActivity", "启动分享功能")
    }

    /**
     * 从表单数据创建临时房源对象
     */
    private fun createHousingFromForm(): Housing {
        return Housing(
            address = etAddress.text.toString().trim(),
            buildingNumber = etBuildingNumber.text.toString().trim(),
            floor = etFloor.text.toString().trim(),
            area = etArea.text.toString().trim(),
            price = etPrice.text.toString().trim(),
            priceUnit = spPriceUnit.selectedItem.toString(),
            propertyType = getSelectedPropertyType(),
            phone = etPhone.text.toString().trim(),
            description = etDescription.text.toString().trim(),
            imageUris = emptyList(),
            isDraft = false
        )
    }

    // 获取选中的房源类型
    private fun getSelectedPropertyType(): String {
        return when (spPropertyType.selectedItemPosition) {
            1 -> "rent"      // 租房
            2 -> "secondhand" // 二手房
            else -> ""       // 空白
        }
    }

    /**
     * 构建分享内容（排除电话号码）
     */
    private fun buildShareContent(housing: Housing): String {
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

    private fun saveHousing(isDraft: Boolean) {
        val address = etAddress.text.toString().trim()
        val buildingNumber = etBuildingNumber.text.toString().trim()
        val floor = etFloor.text.toString().trim()
        val area = etArea.text.toString().trim()
        val price = etPrice.text.toString().trim()
        val priceUnit = spPriceUnit.selectedItem.toString()
        val propertyType = getSelectedPropertyType()
        val phone = etPhone.text.toString().trim()
        val description = etDescription.text.toString().trim()

        Log.d("AddHousingActivity", "保存房源信息 - 编辑模式: $isEditMode, 地址: $address")

        if (!isDraft) {
            if (address.isEmpty() || floor.isEmpty() || area.isEmpty() || price.isEmpty()) {
                Toast.makeText(this, "请填写完整信息", Toast.LENGTH_SHORT).show()
                return
            }
        }

        // 保存图片到内部存储
        val imageUriStrings = imageAdapter.getImageUris().map { uri ->
            saveImageToInternalStorage(uri)
        }

        // 🟢 修改：处理视频（集成OSS上传）
        if (selectedVideoUri != null) {
            // 有视频需要上传，使用协程异步处理
            CoroutineScope(Dispatchers.Main).launch {
                uploadAndSaveHousing(
                    address, buildingNumber, floor, area, price, priceUnit,
                    propertyType, phone, description, imageUriStrings, isDraft
                )
            }
        } else {
            // 没有视频，直接保存
            saveHousingData(
                address, buildingNumber, floor, area, price, priceUnit,
                propertyType, phone, description, imageUriStrings, "", isDraft
            )
        }
    }

    // 🟢 修改：上传视频并保存房源（使用OSS）
    private suspend fun uploadAndSaveHousing(
        address: String, buildingNumber: String, floor: String, area: String, price: String,
        priceUnit: String, propertyType: String, phone: String, description: String,
        imageUriStrings: List<String>, isDraft: Boolean
    ) {
        try {
            // 显示上传进度
            progressDialog.show()

            // 生成唯一的文件名
            val fileName = OSSConfig.generateVideoFileName()

            // 执行视频上传到OSS
            val videoUrl = ossService.uploadVideo(selectedVideoUri!!, fileName)

            // 隐藏进度
            progressDialog.dismiss()

            // 🟢 添加调试日志
            Log.d("AddHousingActivity", "视频上传结果: $videoUrl, 文件名: $fileName")

            // 保存房源数据（包含上传后的视频URL）
            saveHousingData(
                address, buildingNumber, floor, area, price, priceUnit,
                propertyType, phone, description, imageUriStrings, videoUrl ?: "", isDraft
            )

            if (videoUrl == null) {
                Toast.makeText(this, "视频上传失败，但房源已保存", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "视频上传成功", Toast.LENGTH_SHORT).show()
            }

        } catch (e: Exception) {
            progressDialog.dismiss()
            Log.e("AddHousingActivity", "上传视频异常: ${e.message}", e)
            Toast.makeText(this, "视频上传异常: ${e.message}", Toast.LENGTH_LONG).show()

            // 即使上传失败也保存房源（没有视频URL）
            saveHousingData(
                address, buildingNumber, floor, area, price, priceUnit,
                propertyType, phone, description, imageUriStrings, "", isDraft
            )
        }
    }

    // 🟢 新增：保存房源数据的通用方法
    private fun saveHousingData(
        address: String, buildingNumber: String, floor: String, area: String, price: String,
        priceUnit: String, propertyType: String, phone: String, description: String,
        imageUriStrings: List<String>, videoUrl: String, isDraft: Boolean
    ) {
        if (isEditMode && editingHousing != null) {
            // 编辑模式：更新现有房源
            updateExistingHousing(address, buildingNumber, floor, area, price, priceUnit,
                propertyType, phone, description, imageUriStrings, videoUrl, isDraft)
        } else {
            // 新增模式：添加新房源
            createNewHousing(address, buildingNumber, floor, area, price, priceUnit,
                propertyType, phone, description, imageUriStrings, videoUrl, isDraft)
        }
    }

    /**
     * 在保存成功后更新分享按钮状态
     */
    private fun onSaveSuccess(isDraft: Boolean) {
        if (!isDraft) {
            // 如果是正式保存，显示分享按钮
            btnShare.visibility = View.VISIBLE
            Log.d("AddHousingActivity", "正式保存成功，显示分享按钮")
        }

        val message = if (isDraft) "草稿保存成功" else "房源添加成功"
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        Log.d("AddHousingActivity", message)
        finish()
    }

    // 🟢 修改：在保存方法中添加videoUrl参数
    private fun updateExistingHousing(
        address: String, buildingNumber: String, floor: String, area: String, price: String,
        priceUnit: String, propertyType: String, phone: String, description: String,
        imageUriStrings: List<String>, videoUrl: String, isDraft: Boolean
    ) {
        val originalHousing = editingHousing ?: run {
            Toast.makeText(this, "编辑的房源信息不存在", Toast.LENGTH_SHORT).show()
            return
        }

        // 🟢 修改：包含视频URL，如果新上传了视频就用新的，否则保留原来的
        val finalVideoUrl = if (videoUrl.isNotEmpty()) {
            videoUrl // 新上传的视频URL
        } else {
            originalHousing.videoUrl // 保留原来的视频URL
        }

        val updatedHousing = originalHousing.copyWithNewModifyTime().copy(
            address = address,
            buildingNumber = buildingNumber,
            floor = floor,
            area = area,
            price = price,
            priceUnit = priceUnit,
            propertyType = propertyType,
            phone = phone,
            description = description,
            imageUris = imageUriStrings,
            videoUrl = finalVideoUrl, // 🟢 使用正确的视频URL
            videoThumbnail = originalHousing.videoThumbnail, // 🟢 保留原来的缩略图
            videoDescription = originalHousing.videoDescription, // 🟢 保留原来的视频描述
            isDraft = isDraft
        )

        // 更新数据源
        HousingDataSource.updateHousing(updatedHousing)
        onSaveSuccess(isDraft)

        Log.d("AddHousingActivity", "更新房源完成，视频URL: $finalVideoUrl")
    }

    // 🟢 修改：在保存方法中添加videoUrl参数
    private fun createNewHousing(
        address: String, buildingNumber: String, floor: String, area: String, price: String,
        priceUnit: String, propertyType: String, phone: String, description: String,
        imageUriStrings: List<String>, videoUrl: String, isDraft: Boolean
    ) {
        // 🟢 修改：包含视频URL
        val housing = Housing(
            address = address,
            buildingNumber = buildingNumber,
            floor = floor,
            area = area,
            price = price,
            priceUnit = priceUnit,
            propertyType = propertyType,
            phone = phone,
            description = description,
            imageUris = imageUriStrings,
            videoUrl = videoUrl, // 🟢 新增视频URL
            isDraft = isDraft
        )

        HousingDataSource.addHousing(housing)
        onSaveSuccess(isDraft)
    }

    private fun showImagePreview(uri: Uri) {
        Log.d("AddHousingActivity", "显示图片预览: $uri")
        val imageView = ImageView(this)
        imageView.layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            600
        )
        imageView.scaleType = ImageView.ScaleType.FIT_CENTER
        imageView.adjustViewBounds = true
        imageView.setImageURI(uri)

        AlertDialog.Builder(this)
            .setView(imageView)
            .setPositiveButton("关闭") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun confirmDeleteImage(uri: Uri) {
        Log.d("AddHousingActivity", "确认删除图片: $uri")
        AlertDialog.Builder(this)
            .setTitle("删除图片")
            .setMessage("确定要删除这张图片吗？")
            .setPositiveButton("删除") { dialog, _ ->
                imageAdapter.removeImage(uri)
                // 如果没有图片了，隐藏RecyclerView
                if (imageAdapter.itemCount == 0) {
                    rvImageList.visibility = View.GONE
                }
                dialog.dismiss()
                Log.d("AddHousingActivity", "图片已删除，剩余图片数: ${imageAdapter.itemCount}")
            }
            .setNegativeButton("取消") { dialog, _ -> dialog.dismiss() }
            .show()
    }
}