package com.example.myempty.myfetch

import android.content.pm.ApplicationInfo
import android.content.res.AssetManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.IBinder
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method

class HiddenPackageManager {

    private val ipm: Any by lazy {
        val binder: IBinder = SystemServiceHelper.getSystemService("package")
        val descriptor = binder.interfaceDescriptor
        val stubClass = Class.forName("$descriptor\$Stub")
        val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
        asInterface.invoke(null, binder)
    }

    fun getInstalledPackages(flags: Long, userId: Int): List<ApplicationInfo> {
        return try {
            val method = ipm.javaClass.methods.firstOrNull { it.name == "getInstalledPackages" } ?: return emptyList()
            
            val result = when (method.parameterTypes.size) {
                3 -> method.invoke(ipm, flags, userId, 0)
                2 -> method.invoke(ipm, flags.toInt(), userId)
                else -> method.invoke(ipm, flags, userId)
            }

            if (result != null && result.javaClass.name.contains("ParceledListSlice")) {
                val getListMethod = result.javaClass.getMethod("getList")
                val rawList = getListMethod.invoke(result) as? List<*>
                
                return rawList?.mapNotNull { item ->
                    if (item == null) return@mapNotNull null
                    try {
                        val appInfoField = item.javaClass.getField("applicationInfo")
                        appInfoField.get(item) as? ApplicationInfo
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()
            }
            emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun getApplicationLabel(info: ApplicationInfo): String {
        if (!info.nonLocalizedLabel.isNullOrEmpty()) {
            return info.nonLocalizedLabel.toString()
        }
        if (info.labelRes == 0) return info.packageName ?: ""
        
        return try {
            val apkPath = info.publicSourceDir ?: info.sourceDir ?: return info.packageName ?: ""
            val assetManagerClass = AssetManager::class.java
            val assetManager = assetManagerClass.newInstance()
            val addAssetPathMethod = assetManagerClass.getMethod("addAssetPath", String::class.java)
            addAssetPathMethod.invoke(assetManager, apkPath)
            
            val resources = Resources(assetManager, Resources.getSystem().displayMetrics, Resources.getSystem().configuration)
            resources.getString(info.labelRes)
        } catch (e: Exception) {
            info.packageName ?: ""
        }
    }

    // NEW: Dynamic resource extractor that reads the icon Drawable directly from the APK file descriptor
    // This bypasses the PackageManager restriction entirely because it treats the target app as a file path.
    fun getApplicationIconDrawable(info: ApplicationInfo): Drawable? {
        val iconResId = if (info.icon != 0) info.icon else return null
        val apkPath = info.publicSourceDir ?: info.sourceDir ?: return null

        return try {
            val assetManagerClass = AssetManager::class.java
            val assetManager = assetManagerClass.newInstance()
            val addAssetPathMethod = assetManagerClass.getMethod("addAssetPath", String::class.java)
            addAssetPathMethod.invoke(assetManager, apkPath)
            
            val resources = Resources(assetManager, Resources.getSystem().displayMetrics, Resources.getSystem().configuration)
            
            // Fetch the layout drawable asset resource via un-sandboxed access
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                resources.getDrawable(iconResId, null)
            } else {
                resources.getDrawable(iconResId)
            }
        } catch (e: Exception) {
            null
        }
    }
}
