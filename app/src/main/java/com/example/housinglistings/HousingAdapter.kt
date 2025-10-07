package com.example.housinglistings

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class HousingAdapter(
    private var housingList: List<Housing>,
    private val onItemClick: (Housing) -> Unit
) : RecyclerView.Adapter<HousingAdapter.HousingViewHolder>() {

    class HousingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvAddress: TextView = itemView.findViewById(R.id.tvAddress)
        private val tvFloor: TextView = itemView.findViewById(R.id.tvFloor)
        private val tvPrice: TextView = itemView.findViewById(R.id.tvPrice)
        private val tvArea: TextView = itemView.findViewById(R.id.tvArea)
        private val tvPhone: TextView = itemView.findViewById(R.id.tvPhone)
        private val tvDescription: TextView = itemView.findViewById(R.id.tvDescription)
        private val ivHousing: ImageView = itemView.findViewById(R.id.ivHousing)
        private val tvDraftLabel: TextView = itemView.findViewById(R.id.tvDraftLabel)

        // 新增视图
        private val tvBuildingNumber: TextView = itemView.findViewById(R.id.tvBuildingNumber)
        private val tvPropertyType: TextView = itemView.findViewById(R.id.tvPropertyType)
        private val tvCreatedDate: TextView = itemView.findViewById(R.id.tvCreatedDate)
        private val tvLastModifiedDate: TextView = itemView.findViewById(R.id.tvLastModifiedDate)

        fun bind(housing: Housing) {
            tvAddress.text = housing.address
            tvFloor.text = "楼层: ${housing.floor}"
            tvPrice.text = "价格: ${housing.price}${housing.priceUnit}"
            tvArea.text = "面积: ${housing.area}㎡"
            tvPhone.text = "电话: ${housing.phone}"
            tvDescription.text = housing.description

            // 新增字段绑定
            tvBuildingNumber.text = "楼栋号: ${housing.buildingNumber}"

            // 房源类型显示
            val propertyTypeDisplay = housing.getPropertyTypeDisplay()
            if (propertyTypeDisplay.isNotEmpty()) {
                tvPropertyType.text = propertyTypeDisplay
                tvPropertyType.visibility = View.VISIBLE
            } else {
                tvPropertyType.visibility = View.GONE
            }

            // 时间信息显示
            tvCreatedDate.text = "录入: ${housing.createdDate}"
            tvLastModifiedDate.text = "修改: ${housing.lastModifiedDate}"

            // 显示第一张图片（如果有）
            if (housing.imageUris.isNotEmpty()) {
                ivHousing.setImageURI(Uri.parse(housing.imageUris.first()))
                ivHousing.visibility = View.VISIBLE
            } else {
                ivHousing.visibility = View.GONE
            }

            // 显示草稿标记
            tvDraftLabel.visibility = if (housing.isDraft) View.VISIBLE else View.GONE
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HousingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_housing, parent, false)
        return HousingViewHolder(view)
    }

    override fun onBindViewHolder(holder: HousingViewHolder, position: Int) {
        val housing = housingList[position]
        holder.bind(housing)

        // 添加调试代码 - 就这两行
        println("DEBUG: 设置点击事件给房源: ${housing.address}")

        holder.itemView.setOnClickListener {
            println("DEBUG: 点击了房源: ${housing.address}")
            onItemClick(housing)
        }
    }

    override fun getItemCount(): Int = housingList.size

    fun updateList(newList: List<Housing>) {
        housingList = newList
        notifyDataSetChanged()
    }
}