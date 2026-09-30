package com.example.myempty.myfetch

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.RemoteException
import android.util.Base64
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.StringBuilder
import java.io.ByteArrayOutputStream

class MyFetchService : IMyFetchService.Stub() {

    override fun executeCommand(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val output = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.append(line).append("\n")
            }
            process.waitFor()
            output.toString().trim()
        } catch (e: Exception) {
            "ERROR: ${e.message}"
        }
    }

    override fun getInstalledAppsWithLabels(userId: Int, systemApps: Boolean): String {
        val result = StringBuilder()
        val hiddenPm = HiddenPackageManager()

        try {
            val allApps = hiddenPm.getInstalledPackages(0L, userId)

            for (info in allApps) {
                try {
                    val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    if (systemApps && !isSystem) continue
                    if (!systemApps && isSystem) continue

                    val pkg = info.packageName ?: continue
                    
                    var displayLabel = hiddenPm.getApplicationLabel(info)
                    if (displayLabel.isEmpty()) {
                        displayLabel = info.nonLocalizedLabel?.toString() ?: pkg
                    }

                    val labelRes = info.labelRes
                    val iconRes = info.icon
                    val apkPath = info.publicSourceDir ?: info.sourceDir ?: ""

                    result.append(pkg).append("|")
                        .append(displayLabel).append("|")
                        .append(labelRes).append("|")
                        .append(iconRes).append("|")
                        .append(apkPath).append("\n")

                } catch (inner: Exception) {
                    continue 
                }
            }
        } catch (e: Exception) {
            return "ERROR: ${e.message}"
        }
        return result.toString().trim()
    }

    override fun getSingleAppIconBase64(apkPath: String?, iconResId: Int): String {
        if (apkPath.isNullOrEmpty() || iconResId == 0) return ""
        
        return try {
            val hiddenPm = HiddenPackageManager()
            val dummyInfo = ApplicationInfo().apply {
                this.icon = iconResId
                this.sourceDir = apkPath
                this.publicSourceDir = apkPath
            }

            val drawable = hiddenPm.getApplicationIconDrawable(dummyInfo) ?: return ""
            val bitmap = if (drawable is BitmapDrawable) {
                drawable.bitmap
            } else {
                val b = Bitmap.createBitmap(
                    drawable.intrinsicWidth.coerceAtLeast(1),
                    drawable.intrinsicHeight.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                val canvas = Canvas(b)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                b
            }
            
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            ""
        }
    }
// FIXED: Correctly closed brackets version for the native binder reflection transaction engine
override fun installPackagesToUser(
    packageNames: List<String>?,
    targetUserId: Int
): Boolean {

    if (packageNames.isNullOrEmpty()) return false

    var overallSuccess = true
    val resultLog = StringBuilder()

    android.util.Log.d(
        "MYFETCH_INSTALL",
        "INSTALL REQUEST: targetUser=$targetUserId packages=${packageNames.size}"
    )

    try {

        for (pkg in packageNames) {

            val command =
                "cmd package install-existing --user $targetUserId $pkg"

            android.util.Log.d(
                "MYFETCH_INSTALL",
                "COMMAND: $command"
            )

            var out = executeCommand(command)

            if (out.startsWith("ERROR:")) {

                android.util.Log.d(
                    "MYFETCH_INSTALL",
                    "cmd package failed, trying pm: $pkg"
                )

                out = executeCommand(
                    "pm install-existing --user $targetUserId $pkg"
                )
            }

            resultLog.append(pkg)
                .append(" -> ")
                .append(out)
                .append("\n")

            if (
                out.contains("Failure", true) ||
                out.contains("Error", true)
            ) {
                overallSuccess = false
            }
        }

    } catch (e: Exception) {

        e.printStackTrace()
        overallSuccess = false

        android.util.Log.e(
            "MYFETCH_INSTALL",
            "INSTALL EXCEPTION",
            e
        )
    }

    android.util.Log.d(
        "MYFETCH_INSTALL",
        resultLog.toString()
    )

    return overallSuccess
}

override fun installExisting(
    packageName: String,
    targetUserId: Int
): Boolean {

    return installPackagesToUser(
        listOf(packageName),
        targetUserId
    )
}
}