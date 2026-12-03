package com.hmashik.nexacloud.utils

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.io.File

data class ApkPackageDetails(
    val fileName: String,
    val fileSizeBytes: Long,
    val filePath: String,
    val appLabel: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int?,
    val targetSdk: Int?,
    val permissions: List<String>
)

object ApkInspector {
    fun inspectApkFile(context: Context, apkFile: File): ApkPackageDetails? {
        if (!apkFile.exists() || !apkFile.name.endsWith(".apk", ignoreCase = true)) return null
        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS
        @Suppress("DEPRECATION")
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } ?: return null

        val appInfo = info.applicationInfo?.apply {
            sourceDir = apkFile.absolutePath
            publicSourceDir = apkFile.absolutePath
        }

        val label = appInfo?.loadLabel(pm)?.toString() ?: apkFile.nameWithoutExtension
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

        return ApkPackageDetails(
            fileName = apkFile.name,
            fileSizeBytes = apkFile.length(),
            filePath = apkFile.absolutePath,
            appLabel = label,
            packageName = info.packageName ?: "Unknown",
            versionName = info.versionName ?: "Unknown",
            versionCode = versionCode,
            minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo?.minSdkVersion else null,
            targetSdk = appInfo?.targetSdkVersion,
            permissions = info.requestedPermissions?.toList() ?: emptyList()
        )
    }

    fun inspectApkUri(context: Context, uri: Uri): ApkPackageDetails? {
        val staged = FileUtils.stageUriToCacheSubdir(context, uri, "viewer_temp", "apk_${System.currentTimeMillis()}")
        return inspectApkFile(context, staged.stagedFile)
    }

    fun scanDownloadedApks(context: Context): List<ApkPackageDetails> {
        val dir = File(context.filesDir, "downloads")
        if (!dir.exists()) return emptyList()
        return dir.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
            .mapNotNull { inspectApkFile(context, it) }
            .toList()
    }
}
