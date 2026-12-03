package com.hmashik.nexacloud.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

data class ApkArchiveMetadata(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val icon: Bitmap?,
    val sizeBytes: Long
)

sealed interface ApkInstallLaunchResult {
    data object LaunchedInstaller : ApkInstallLaunchResult
    data object RequestedUnknownSourcesPermission : ApkInstallLaunchResult
    data class Error(val message: String) : ApkInstallLaunchResult
}

object ApkInstallerHelper {

    fun isApkFile(fileName: String, mimeType: String = ""): Boolean {
        return mimeType.equals("application/vnd.android.package-archive", ignoreCase = true) ||
            fileName.endsWith(".apk", ignoreCase = true)
    }

    fun installApkWithFeedback(
        context: Context,
        apkFile: File,
        feedbackController: com.hmashik.nexacloud.ui.components.NexaFeedbackController? = null
    ): ApkInstallLaunchResult {
        val result = installApk(context, apkFile)
        when (result) {
            is ApkInstallLaunchResult.LaunchedInstaller -> {
                feedbackController?.showInfoToast("Opening Android package installer…")
            }
            is ApkInstallLaunchResult.RequestedUnknownSourcesPermission -> {
                if (feedbackController != null) {
                    feedbackController.showAlertDialog(
                        title = "Allow App Installs",
                        message = "Enable 'Allow from this source' for NexaCloud, then tap the APK again to install."
                    )
                } else {
                    android.widget.Toast.makeText(
                        context,
                        "Enable 'Allow from this source' for NexaCloud, then tap the APK again.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
            is ApkInstallLaunchResult.Error -> {
                if (feedbackController != null) {
                    feedbackController.showErrorToast(result.message)
                } else {
                    android.widget.Toast.makeText(context, result.message, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        return result
    }

    fun inspectApkArchive(context: Context, apkFile: File): ApkArchiveMetadata? {
        if (!apkFile.exists()) return null
        return runCatching {
            val pm = context.packageManager
            val flags = PackageManager.GET_ACTIVITIES
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            } ?: return null

            info.applicationInfo?.let { appInfo ->
                appInfo.sourceDir = apkFile.absolutePath
                appInfo.publicSourceDir = apkFile.absolutePath
            }
            val label = info.applicationInfo?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
                ?: apkFile.nameWithoutExtension
            val iconBmp = info.applicationInfo?.loadIcon(pm)?.toBitmapOrNull()
            val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            ApkArchiveMetadata(
                appName = label,
                packageName = info.packageName ?: "unknown.package",
                versionName = info.versionName ?: "1.0",
                versionCode = vCode,
                icon = iconBmp,
                sizeBytes = apkFile.length()
            )
        }.getOrNull()
    }

    fun installApk(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!apkFile.exists()) {
            return ApkInstallLaunchResult.Error("APK file not found on device.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(settingsIntent)
                ApkInstallLaunchResult.RequestedUnknownSourcesPermission
            }.getOrElse {
                ApkInstallLaunchResult.Error(it.localizedMessage ?: "Enable 'Install unknown apps' in Android Settings.")
            }
        }

        return runCatching {
            // Copy to cacheDir/apk_share if FileProvider fails on raw storage path
            val providerUri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            }.getOrElse {
                val shareDir = File(context.cacheDir, "apk_share").apply { mkdirs() }
                val staged = File(shareDir, apkFile.name)
                if (!staged.exists() || staged.length() != apkFile.length()) {
                    FileUtils.copyFileStreaming(apkFile, staged)
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", staged)
            }

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(providerUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallLaunchResult.LaunchedInstaller
        }.getOrElse { err ->
            ApkInstallLaunchResult.Error(err.localizedMessage ?: "Unable to launch package installer.")
        }
    }

    private fun Drawable.toBitmapOrNull(): Bitmap? {
        if (this is BitmapDrawable && bitmap != null) return bitmap
        val w = intrinsicWidth.takeIf { it > 0 } ?: 96
        val h = intrinsicHeight.takeIf { it > 0 } ?: 96
        return runCatching {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            setBounds(0, 0, canvas.width, canvas.height)
            draw(canvas)
            bmp
        }.getOrNull()
    }
}
