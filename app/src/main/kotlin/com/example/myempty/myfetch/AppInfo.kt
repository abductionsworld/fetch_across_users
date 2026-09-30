package com.example.myempty.myfetch

import android.graphics.drawable.Drawable

data class AppInfo(
    var appName: String,
    var packageName: String,
    var icon: Drawable,
    var selected: Boolean = false,
    var apkPath: String = "",
    var iconRes: Int = 0
)
