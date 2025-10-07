package com.example.housinglistings

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView

class ImageAdapter(
    private var imageUris: MutableList<Uri>,
    private val onImageClick: (Uri) -> Unit,
    private val onDeleteClick: (Uri) -> Unit
) : RecyclerView.Adapter<ImageAdapter.ImageViewHolder>() {

    inner class ImageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imageView: ImageView = itemView.findViewById(R.id.ivThumbnail)
        val deleteButton: ImageButton = itemView.findViewById(R.id.btnDeleteImage)

        init {
            // 确保图片视图可以正确显示图片
            imageView.scaleType = ImageView.ScaleType.CENTER_CROP
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_image, parent, false)
        return ImageViewHolder(view)
    }

    override fun onBindViewHolder(holder: ImageViewHolder, position: Int) {
        val imageUri = imageUris[position]

        // 直接设置图片URI
        holder.imageView.setImageURI(imageUri)

        holder.imageView.setOnClickListener {
            onImageClick(imageUri)
        }

        holder.deleteButton.setOnClickListener {
            onDeleteClick(imageUri)
        }
    }

    override fun getItemCount(): Int = imageUris.size

    fun addImage(uri: Uri) {
        imageUris.add(uri)
        notifyItemInserted(imageUris.size - 1)
    }

    fun removeImage(uri: Uri) {
        val position = imageUris.indexOf(uri)
        if (position != -1) {
            imageUris.removeAt(position)
            notifyItemRemoved(position)
        }
    }

    fun getImageUris(): List<Uri> = imageUris.toList()

    // 新增：更新整个列表的方法
    fun updateImages(newUris: List<Uri>) {
        imageUris.clear()
        imageUris.addAll(newUris)
        notifyDataSetChanged()
    }
}