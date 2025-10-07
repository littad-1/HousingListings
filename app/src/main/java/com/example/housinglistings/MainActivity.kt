package com.example.housinglistings

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.util.Locale
import java.io.Serializable

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: HousingAdapter
    private lateinit var etSearch: EditText
    private lateinit var btnClearFilter: Button
    private lateinit var fabAdd: FloatingActionButton

    // 新增：房源类型筛选按钮
    private lateinit var btnFilterRent: Button
    private lateinit var btnFilterSecondhand: Button

    // 使用 HousingDataSource 替代模拟数据源
    private val allHousingList get() = HousingDataSource.getAllHousing()
    private var filteredList = mutableListOf<Housing>()

    // 新增：筛选状态
    private var currentSearchQuery = ""
    private var selectedPropertyType: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 初始化数据源（必须调用！）
        HousingDataSource.init(this)

        initViews()
        setupRecyclerView()
        setupClickListeners()
        setupSearchFunction()

        // 加载数据
        loadHousingData()
    }

    private fun initViews() {
        recyclerView = findViewById(R.id.rv_housing_list)
        etSearch = findViewById(R.id.et_search)
        btnClearFilter = findViewById(R.id.btn_clear_filter)
        fabAdd = findViewById(R.id.fab_add)

        // 新增：初始化筛选按钮
        btnFilterRent = findViewById(R.id.btn_filter_rent)
        btnFilterSecondhand = findViewById(R.id.btn_filter_secondhand)

        // 🔧 新增：初始化设置按钮
        val btnSettings = findViewById<Button>(R.id.btn_settings)
    }

    private fun setupRecyclerView() {
        adapter = HousingAdapter(filteredList) { housing ->
            // 点击房源项的处理
            showHousingDetails(housing)
        }
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    private fun setupClickListeners() {
        fabAdd.setOnClickListener {
            val intent = Intent(this, AddHousingActivity::class.java)
            startActivity(intent)
        }

        btnClearFilter.setOnClickListener {
            clearAllFilters()
        }

        // 新增：房源类型筛选按钮点击事件
        btnFilterRent.setOnClickListener {
            togglePropertyTypeFilter("rent")
        }

        btnFilterSecondhand.setOnClickListener {
            togglePropertyTypeFilter("secondhand")
        }

        // 🔧 新增：设置按钮点击事件
        val btnSettings = findViewById<Button>(R.id.btn_settings)
        btnSettings.setOnClickListener {
            Log.d("MainActivity", "点击设置按钮")
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }
    }

    // 新增：切换房源类型筛选
    private fun togglePropertyTypeFilter(propertyType: String) {
        if (selectedPropertyType == propertyType) {
            // 如果已经选中，则取消选中
            selectedPropertyType = null
            updateFilterButtonAppearance()
        } else {
            // 选中新的类型
            selectedPropertyType = propertyType
            updateFilterButtonAppearance()
        }
        applyFilters()
    }

    // 新增：更新筛选按钮外观
    private fun updateFilterButtonAppearance() {
        // 重置所有按钮样式
        btnFilterRent.backgroundTintList = ContextCompat.getColorStateList(this, android.R.color.darker_gray)
        btnFilterRent.setTextColor(ContextCompat.getColor(this, android.R.color.secondary_text_dark))

        btnFilterSecondhand.backgroundTintList = ContextCompat.getColorStateList(this, android.R.color.darker_gray)
        btnFilterSecondhand.setTextColor(ContextCompat.getColor(this, android.R.color.secondary_text_dark))

        // 设置选中按钮的样式
        when (selectedPropertyType) {
            "rent" -> {
                btnFilterRent.backgroundTintList = ContextCompat.getColorStateList(this, android.R.color.holo_blue_dark)
                btnFilterRent.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            }
            "secondhand" -> {
                btnFilterSecondhand.backgroundTintList = ContextCompat.getColorStateList(this, android.R.color.holo_green_dark)
                btnFilterSecondhand.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            }
        }
    }

    // 新增：清除所有筛选
    private fun clearAllFilters() {
        etSearch.text.clear()
        selectedPropertyType = null
        currentSearchQuery = ""
        updateFilterButtonAppearance()
        filteredList.clear()
        filteredList.addAll(allHousingList)
        adapter.updateList(filteredList)
    }

    // 修改：应用所有筛选条件
    private fun applyFilters() {
        filteredList.clear()

        if (currentSearchQuery.isEmpty() && selectedPropertyType == null) {
            // 没有筛选条件，显示所有
            filteredList.addAll(allHousingList)
        } else {
            allHousingList.forEach { housing ->
                var matchesSearch = currentSearchQuery.isEmpty()
                var matchesPropertyType = selectedPropertyType == null

                // 检查搜索条件
                if (!matchesSearch) {
                    val lowerCaseQuery = currentSearchQuery.lowercase(Locale.getDefault())
                    val draftKeywords = listOf("草稿", "draft", "未发布", "暂存")
                    val isSearchingDraft = draftKeywords.any { keyword ->
                        lowerCaseQuery.contains(keyword)
                    }

                    if (isSearchingDraft && lowerCaseQuery.trim().length <= 10) {
                        matchesSearch = housing.isDraft
                    } else {
                        val searchTerms = lowerCaseQuery.split(" ").filter { it.isNotBlank() }
                        matchesSearch = searchTerms.all { term ->
                            val isDraftTerm = draftKeywords.any { keyword -> term.contains(keyword) }
                            if (isDraftTerm) {
                                housing.isDraft
                            } else {
                                housing.address.contains(term, ignoreCase = true) ||
                                        housing.floor.contains(term, ignoreCase = true) ||
                                        housing.price.contains(term, ignoreCase = true) ||
                                        housing.area.contains(term, ignoreCase = true) ||
                                        housing.phone.contains(term, ignoreCase = true) ||
                                        housing.description.contains(term, ignoreCase = true)
                            }
                        }
                    }
                }

                // 检查房源类型条件
                if (!matchesPropertyType) {
                    matchesPropertyType = housing.propertyType == selectedPropertyType
                }

                // 同时满足搜索条件和房源类型条件
                if (matchesSearch && matchesPropertyType) {
                    filteredList.add(housing)
                }
            }
        }
        adapter.updateList(filteredList)
    }

    private fun setupSearchFunction() {
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                currentSearchQuery = s.toString()
                applyFilters()
            }
        })
    }

    private fun loadHousingData() {
        // 如果数据源为空，添加示例数据（只在第一次运行时添加）
        if (allHousingList.isEmpty()) {
            addSampleData()
        }
        clearAllFilters() // 修改：使用 clearAllFilters 来初始化列表
        Log.d("MainActivity", "数据加载完成，共 ${filteredList.size} 条房源")
    }

    private fun addSampleData() {
        Log.d("MainActivity", "添加示例数据")
        // 修改示例数据以匹配新的 Housing 数据类结构
        HousingDataSource.addHousing(Housing(
            address = "北京市朝阳区建国门外大街1号",
            floor = "15",
            area = "85",
            price = "8000",
            priceUnit = "元/月",
            phone = "13800138000",
            description = "近地铁，精装修",
            imageUris = listOf(),
            isDraft = false,
            buildingNumber = "A栋",
            propertyType = "rent" // 租房
        ))

        HousingDataSource.addHousing(Housing(
            address = "上海市浦东新区陆家嘴环路1000号",
            floor = "25",
            area = "120",
            price = "12000",
            priceUnit = "元/月",
            phone = "13900139000",
            description = "江景房，豪华装修",
            imageUris = listOf(),
            isDraft = false,
            buildingNumber = "B栋",
            propertyType = "rent" // 租房
        ))

        HousingDataSource.addHousing(Housing(
            address = "广州市天河区珠江新城",
            floor = "10",
            area = "75",
            price = "6000",
            priceUnit = "元/月",
            phone = "13600136000",
            description = "学区房，交通便利",
            imageUris = listOf(),
            isDraft = false,
            buildingNumber = "C栋",
            propertyType = "secondhand" // 二手房
        ))

        HousingDataSource.addHousing(Housing(
            address = "深圳市南山区科技园",
            floor = "18",
            area = "95",
            price = "3500000",
            priceUnit = "元",
            phone = "13700137000",
            description = "全新装修，拎包入住",
            imageUris = listOf(),
            isDraft = false,
            buildingNumber = "D栋",
            propertyType = "secondhand" // 二手房
        ))
    }

    private fun showHousingDetails(housing: Housing) {
        Log.d("MainActivity", "点击房源: ${housing.address}")
        try {
            // 跳转到房源详情页面
            @Suppress("DEPRECATION")
            val intent = Intent(this, HousingDetailActivity::class.java).apply {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    putExtra("HOUSING_ITEM", housing)
                } else {
                    putExtra("HOUSING_ITEM", housing as Serializable)
                }
            }
            Log.d("MainActivity", "准备启动详情页")
            startActivity(intent)
            Log.d("MainActivity", "详情页启动完成")
        } catch (e: Exception) {
            Log.e("MainActivity", "启动详情页失败: ${e.message}", e)
            Toast.makeText(this, "打开详情页失败", Toast.LENGTH_SHORT).show()
        }
    }

    // 添加此方法，当从添加页面返回时刷新列表
    override fun onResume() {
        super.onResume()
        loadHousingData()
    }
}