package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progress: Float,
    ) : ApkDownloadState

    data class Downloaded(
        val filePath: String,
        val sizeBytes: Long,
    ) : ApkDownloadState

    data class Failed(
        val message: String,
    ) : ApkDownloadState
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsUnknownSourcesPermission : InstallLaunchResult
    data class Error(val message: String) : InstallLaunchResult
}

class ApkDownloadManager(
    private val context: Context,
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val apkDir: File
        get() = File(context.filesDir, APK_DIRECTORY_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun targetFileFor(assetId: Long, fileName: String): File {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        return File(apkDir, "${assetId}_$safeName")
    }

    fun findDownloadedApks(): Map<Long, ApkDownloadState.Downloaded> {
        val dir = apkDir
        if (!dir.exists()) return emptyMap()
        val result = mutableMapOf<Long, ApkDownloadState.Downloaded>()
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".apk", ignoreCase = true) && file.length() > 0L) {
                val idPrefix = file.name.substringBefore('_').toLongOrNull()
                if (idPrefix != null) {
                    result[idPrefix] = ApkDownloadState.Downloaded(
                        filePath = file.absolutePath,
                        sizeBytes = file.length(),
                    )
                }
            }
        }
        return result
    }

    fun totalDownloadedBytes(): Long {
        val dir = apkDir
        if (!dir.exists()) return 0L
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
            ?.sumOf { it.length() }
            ?: 0L
    }

    fun deleteApkFile(filePath: String): Boolean {
        val file = File(filePath)
        return if (file.exists()) file.delete() else true
    }

    fun clearAllApks() {
        apkDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun downloadApk(
        asset: ApkAsset,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progress: Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val destination = targetFileFor(asset.id, asset.fileName)
        val tempFile = File(apkDir, "${destination.name}.part")
        if (tempFile.exists()) tempFile.delete()

        val request = Request.Builder()
            .url(asset.downloadUrl)
            .header("User-Agent", "Axis-Android-AppHub/1.0")
            .build()

        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: throw IOException("Empty response body from GitHub")
                val expectedTotal = body.contentLength().takeIf { it > 0L } ?: asset.sizeBytes

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var bytesCopied = 0L
                        var lastEmitTime = 0L

                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesCopied += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 80L || bytesCopied == expectedTotal) {
                                lastEmitTime = now
                                val fraction = if (expectedTotal > 0L) {
                                    (bytesCopied.toFloat() / expectedTotal.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                onProgress(bytesCopied, expectedTotal, fraction)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (destination.exists()) destination.delete()
            if (!tempFile.renameTo(destination)) {
                tempFile.copyTo(destination, overwrite = true)
                tempFile.delete()
            }
            destination
        } catch (ce: CancellationException) {
            call.cancel()
            if (tempFile.exists()) tempFile.delete()
            throw ce
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchApkInstaller(filePath: String): InstallLaunchResult {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) {
            return InstallLaunchResult.Error("APK file not found on device. Download it again.")
        }
        if (!canRequestPackageInstalls()) {
            return InstallLaunchResult.NeedsUnknownSourcesPermission
        }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        }.getOrElse { error ->
            InstallLaunchResult.Error(error.localizedMessage ?: "Unable to open Android package installer.")
        }
    }

    companion object {
        private const val APK_DIRECTORY_NAME = "apks"
    }
}
