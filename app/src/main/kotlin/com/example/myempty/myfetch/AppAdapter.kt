package com.example.myempty.myfetch

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AppAdapter(
    private var apps: List<AppInfo>
) : RecyclerView.Adapter<AppAdapter.AppViewHolder>() {

    class AppViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.appIcon)
        val name: TextView = view.findViewById(R.id.appName)
        val check: CheckBox = view.findViewById(R.id.checkBox)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app, parent, false)
        return AppViewHolder(view)
    }

    override fun getItemCount(): Int = apps.size

    override fun onBindViewHolder(
        holder: AppViewHolder,
        position: Int
    ) {
        val app = apps[position]
        val context = holder.itemView.context

        holder.name.text = app.appName
        holder.icon.setImageDrawable(getRoundedDrawable(context.resources, app.icon))

        holder.check.setOnCheckedChangeListener(null)
        holder.check.isChecked = app.selected

        holder.check.setOnCheckedChangeListener { _, isChecked ->
            app.selected = isChecked

            (context as? AppListActivity)?.let { activity ->
                activity.runOnUiThread {
                    val installBtn = activity.findViewById<android.widget.Button>(R.id.installButton)
                    installBtn?.isEnabled = apps.any { it.selected }
                }
            }
        }

        // Check global cache first
        val cachedBase64 = AppDataRepository.iconCache[app.packageName]
        if (!cachedBase64.isNullToEmpty()) {
            val imageBytes = android.util.Base64.decode(cachedBase64, android.util.Base64.DEFAULT)
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            if (bitmap != null) {
                val realIcon = BitmapDrawable(context.resources, bitmap)
                app.icon = realIcon
                holder.icon.setImageDrawable(getRoundedDrawable(context.resources, realIcon))
                return
            }
        }

        // On-demand asset extraction over Shizuku Binder using AppDataRepository
        if (app.apkPath.isNotEmpty() && app.iconRes != 0) {
            Thread {
                try {
                    val service = AppDataRepository.activeService
                    val base64Str = service?.getSingleAppIconBase64(app.apkPath, app.iconRes) ?: ""

                    if (base64Str.isNotEmpty()) {
                        AppDataRepository.iconCache[app.packageName] = base64Str

                        val imageBytes = android.util.Base64.decode(base64Str, android.util.Base64.DEFAULT)
                        val bitmap = android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                        
                        if (bitmap != null) {
                            val realIcon = BitmapDrawable(context.resources, bitmap)
                            app.icon = realIcon

                            holder.itemView.post {
                                if (holder.adapterPosition == position) {
                                    holder.icon.setImageDrawable(getRoundedDrawable(context.resources, realIcon))
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }.start()
        }
    }

    fun updateList(newList: List<AppInfo>) {
        apps = newList
        notifyDataSetChanged()
    }

    private fun getRoundedDrawable(resources: android.content.res.Resources, drawable: Drawable): Drawable {
        return try {
            val width = drawable.intrinsicWidth.coerceAtLeast(100)
            val height = drawable.intrinsicHeight.coerceAtLeast(100)

            val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outputBitmap)

            val path = Path()
            val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())

            val cornerRadius = width * 0.20f
            path.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
            canvas.clipPath(path)

            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)

            BitmapDrawable(resources, outputBitmap)
        } catch (e: Exception) {
            drawable
        }
    }

    private fun String?.isNullToEmpty(): Boolean = this == null || this.isEmpty()
}
