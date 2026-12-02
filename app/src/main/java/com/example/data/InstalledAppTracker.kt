package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.util.AxisFormatters
import java.io.File

data class InstalledAppInfo(
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val lastUpdateTimeMillis: Long,
)

data class ApkArchiveInfo(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
)

sealed interface InstalledAppStatus {
    data object NotInstalled : InstalledAppStatus

    data class UpToDate(
        val packageName: String,
        val appLabel: String,
        val installedVersionName: String,
        val installedVersionCode: Long,
    ) : InstalledAppStatus

    data class UpdateAvailable(
        val packageName: String,
        val appLabel: String,
        val installedVersionName: String,
        val installedVersionCode: Long,
        val availableTagName: String,
    ) : InstalledAppStatus
}

class InstalledAppTracker(
    private val context: Context,
) {
    private val pm: PackageManager = context.packageManager

    fun queryInstalledLaunchableApps(): List<InstalledAppInfo> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seenPackages = LinkedHashSet<String>()
        val apps = mutableListOf<InstalledAppInfo>()
        for (resolve in resolveInfos) {
            val pkgName = resolve.activityInfo?.packageName ?: continue
            if (!seenPackages.add(pkgName)) continue

            val pkgInfo = getPackageInfoSafe(pkgName) ?: continue
            val label = resolve.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkgName }
            apps.add(pkgInfo.toInstalledAppInfo(label))
        }
        return apps.sortedBy { it.appLabel.lowercase() }
    }

    fun getInstalledApp(packageName: String): InstalledAppInfo? {
        val pkgInfo = getPackageInfoSafe(packageName) ?: return null
        val appInfo = pkgInfo.applicationInfo
        val label = if (appInfo != null) {
            runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(packageName)
        } else {
            packageName
        }
        return pkgInfo.toInstalledAppInfo(label)
    }

    fun isPackageInstalled(packageName: String): Boolean = getPackageInfoSafe(packageName) != null

    fun inspectApkFile(filePath: String): ApkArchiveInfo? {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) return null
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(filePath, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(filePath, 0)
            }
        }.getOrNull() ?: return null

        val pkgName = pkgInfo.packageName ?: return null
        return ApkArchiveInfo(
            packageName = pkgName,
            versionName = pkgInfo.versionName.orEmpty(),
            versionCode = pkgInfo.extractVersionCode(),
        )
    }

    fun launchUninstall(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchInstalledApp(packageName: String): Boolean {
        return runCatching {
            val intent = pm.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun evaluateStatuses(
        repos: List<AxisAppEntry>,
        installedApps: List<InstalledAppInfo>,
        savedLinks: Map<String, RepoPackageLink>,
        downloads: Map<Long, ApkDownloadState>,
    ): Map<String, InstalledAppStatus> {
        val installedByPackage = installedApps.associateBy { it.packageName }
        val result = mutableMapOf<String, InstalledAppStatus>()

        for (repo in repos) {
            val savedLink = savedLinks[repo.name]
            val latestApkRelease = repo.latestApkRelease
            val primaryApk = latestApkRelease?.primaryApk

            // Inspect cached local APK if available to get exact packageName & versionCode
            val cachedApkState = primaryApk?.let { downloads[it.id] as? ApkDownloadState.Downloaded }
            val cachedApkInfo = cachedApkState?.let { inspectApkFile(it.filePath) }

            // Resolve installed app in priority order:
            // 1. Saved explicit/learned package link
            // 2. Package name from downloaded APK archive
            // 3. Heuristic match against launchable installed apps
            val resolvedPackageName = if (repo.ownerLogin.equals("IOTechnologies1995", true) && repo.name.equals("AXIS", true)) {
                context.packageName
            } else {
                listOfNotNull(savedLink?.packageName, cachedApkInfo?.packageName,
                    findMatchingInstalledPackage(repo, installedApps)?.packageName)
                    .firstOrNull { installedByPackage.containsKey(it) || isPackageInstalled(it) }
            }

            val installedInfo = resolvedPackageName?.let { pkg ->
                installedByPackage[pkg] ?: getInstalledApp(pkg)
            }

            if (installedInfo == null) {
                result[repo.name] = InstalledAppStatus.NotInstalled
                continue
            }

            if (latestApkRelease == null) {
                result[repo.name] = InstalledAppStatus.UpToDate(
                    packageName = installedInfo.packageName,
                    appLabel = installedInfo.appLabel,
                    installedVersionName = installedInfo.versionName.ifBlank { "v${installedInfo.versionCode}" },
                    installedVersionCode = installedInfo.versionCode,
                )
                continue
            }

            val isNewerAvailable = isNewerVersionAvailable(
                latestRelease = latestApkRelease,
                installed = installedInfo,
                savedLink = savedLink,
                cachedApkInfo = cachedApkInfo,
            )

            result[repo.name] = if (isNewerAvailable) {
                InstalledAppStatus.UpdateAvailable(
                    packageName = installedInfo.packageName,
                    appLabel = installedInfo.appLabel,
                    installedVersionName = installedInfo.versionName.ifBlank { "v${installedInfo.versionCode}" },
                    installedVersionCode = installedInfo.versionCode,
                    availableTagName = latestApkRelease.tagName,
                )
            } else {
                InstalledAppStatus.UpToDate(
                    packageName = installedInfo.packageName,
                    appLabel = installedInfo.appLabel,
                    installedVersionName = installedInfo.versionName.ifBlank { "v${installedInfo.versionCode}" },
                    installedVersionCode = installedInfo.versionCode,
                )
            }
        }
        return result
    }

    private fun isNewerVersionAvailable(
        latestRelease: AppRelease,
        installed: InstalledAppInfo,
        savedLink: RepoPackageLink?,
        cachedApkInfo: ApkArchiveInfo?,
    ): Boolean {
        // 1. Exact check against downloaded APK's manifest versionCode/versionName
        if (cachedApkInfo != null && cachedApkInfo.packageName == installed.packageName) {
            if (cachedApkInfo.versionCode > installed.versionCode) return true
            if (cachedApkInfo.versionCode < installed.versionCode) return false
            val semCompare = compareVersionStrings(cachedApkInfo.versionName, installed.versionName)
            if (semCompare != null) return semCompare > 0
            return false
        }

        // 2. If AXIS installed this exact tag and versionCode hasn't changed, definitely up to date
        if (savedLink != null &&
            savedLink.packageName == installed.packageName &&
            savedLink.lastInstalledTag.isNotBlank() &&
            savedLink.lastInstalledTag.equals(latestRelease.tagName, ignoreCase = true)
        ) {
            return false
        }

        // 3. Semantic version comparison between GitHub release tag and installed versionName
        val semCompare = if (latestRelease.tagName.startsWith("alpha-", ignoreCase = true)) null
            else compareVersionStrings(latestRelease.tagName, installed.versionName)
        if (semCompare != null) {
            return semCompare > 0
        }

        // 4. Fallback: compare against lastInstalledTag if recorded
        if (savedLink != null && savedLink.lastInstalledTag.isNotBlank()) {
            val tagCompare = if (latestRelease.tagName.startsWith("alpha-", true) && savedLink.lastInstalledTag.startsWith("alpha-", true)) {
                val latest = latestRelease.tagName.split('-').drop(1).mapNotNull { it.toLongOrNull() }
                val previous = savedLink.lastInstalledTag.split('-').drop(1).mapNotNull { it.toLongOrNull() }
                if (latest.size == 2 && previous.size == 2) {
                    latest[0].compareTo(previous[0]).takeIf { it != 0 } ?: latest[1].compareTo(previous[1])
                } else null
            } else if (latestRelease.tagName.startsWith("alpha-", true)) null
            else compareVersionStrings(latestRelease.tagName, savedLink.lastInstalledTag)
            if (tagCompare != null) return tagCompare > 0
            return !latestRelease.tagName.equals(savedLink.lastInstalledTag, ignoreCase = true)
        }

        // 5. Fallback: release published strictly after the installed app's lastUpdateTime (+2 min buffer)
        val publishedMillis = AxisFormatters.parseIsoToMillis(latestRelease.publishedAt) ?: return false
        return publishedMillis > installed.lastUpdateTimeMillis + 120_000L
    }

    private fun findMatchingInstalledPackage(
        repo: AxisAppEntry,
        installedApps: List<InstalledAppInfo>,
    ): InstalledAppInfo? {
        val repoNorm = normalizeIdentifier(repo.name)
        val displayNorm = normalizeIdentifier(repo.displayName)
        if (repoNorm.length < 3) return null

        val apkBaseNorm = repo.latestApkRelease?.primaryApk?.fileName
            ?.substringBeforeLast('.')
            ?.replace(Regex("[-_.]v?\\d+.*$", RegexOption.IGNORE_CASE), "")
            ?.let(::normalizeIdentifier)
            .orEmpty()

        return installedApps.firstOrNull { app ->
            val labelNorm = normalizeIdentifier(app.appLabel)
            val pkgTailNorm = normalizeIdentifier(app.packageName.substringAfterLast('.'))
            val pkgFullNorm = normalizeIdentifier(app.packageName)

            labelNorm == repoNorm ||
                labelNorm == displayNorm ||
                pkgTailNorm == repoNorm ||
                (apkBaseNorm.length >= 4 && (labelNorm == apkBaseNorm || pkgTailNorm == apkBaseNorm)) ||
                (repoNorm.length >= 5 && pkgFullNorm.endsWith(repoNorm))
        }
    }

    private fun normalizeIdentifier(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun getPackageInfoSafe(packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
        }.getOrNull()
    }

    private fun PackageInfo.extractVersionCode(): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            longVersionCode
        } else {
            @Suppress("DEPRECATION")
            versionCode.toLong()
        }
    }

    private fun PackageInfo.toInstalledAppInfo(label: String): InstalledAppInfo {
        return InstalledAppInfo(
            packageName = packageName,
            appLabel = label,
            versionName = versionName.orEmpty(),
            versionCode = extractVersionCode(),
            lastUpdateTimeMillis = lastUpdateTime,
        )
    }

    companion object {
        /**
         * Compares two version strings (e.g. "v1.4.2-exp" vs "1.4.0").
         * Returns > 0 if candidate > current, 0 if equal, < 0 if candidate < current,
         * or null if either string cannot be parsed into numeric version components.
         */
        fun compareVersionStrings(candidate: String, current: String): Int? {
            val candParsed = parseVersion(candidate) ?: return null
            val currParsed = parseVersion(current) ?: return null

            val maxLen = maxOf(candParsed.numbers.size, currParsed.numbers.size)
            for (i in 0 until maxLen) {
                val a = candParsed.numbers.getOrElse(i) { 0 }
                val b = currParsed.numbers.getOrElse(i) { 0 }
                if (a != b) return a.compareTo(b)
            }

            // Equal numeric core: stable (no prerelease suffix) > prerelease
            return when {
                candParsed.prerelease == currParsed.prerelease -> 0
                candParsed.prerelease.isEmpty() -> 1
                currParsed.prerelease.isEmpty() -> -1
                else -> candParsed.prerelease.compareTo(currParsed.prerelease, ignoreCase = true)
            }
        }

        private data class ParsedVersion(
            val numbers: List<Int>,
            val prerelease: String,
        )

        private fun parseVersion(raw: String): ParsedVersion? {
            val trimmed = raw.trim().removePrefix("v").removePrefix("V")
            val match = Regex("(\\d+(?:\\.\\d+)*)(?:[-_+.]([a-zA-Z0-9._-]+))?").matchEntire(trimmed)
                ?: return null
            val numbers = match.groupValues[1]
                .split('.')
                .mapNotNull { it.toIntOrNull() }
            if (numbers.isEmpty()) return null
            val prerelease = match.groupValues.getOrElse(2) { "" }
            return ParsedVersion(numbers = numbers, prerelease = prerelease)
        }
    }
}
