package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubOwnerDto(
    @Json(name = "login") val login: String = "",
    @Json(name = "avatar_url") val avatarUrl: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubRepoDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "name") val name: String = "",
    @Json(name = "full_name") val fullName: String = "",
    @Json(name = "description") val description: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "homepage") val homepage: String? = null,
    @Json(name = "language") val language: String? = null,
    @Json(name = "stargazers_count") val stargazersCount: Int = 0,
    @Json(name = "forks_count") val forksCount: Int = 0,
    @Json(name = "open_issues_count") val openIssuesCount: Int = 0,
    @Json(name = "updated_at") val updatedAt: String = "",
    @Json(name = "pushed_at") val pushedAt: String? = null,
    @Json(name = "default_branch") val defaultBranch: String = "main",
    @Json(name = "topics") val topics: List<String> = emptyList(),
    @Json(name = "archived") val archived: Boolean = false,
    @Json(name = "fork") val fork: Boolean = false,
    @Json(name = "owner") val owner: GitHubOwnerDto = GitHubOwnerDto(),
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseAssetDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "name") val name: String = "",
    @Json(name = "label") val label: String? = null,
    @Json(name = "content_type") val contentType: String = "",
    @Json(name = "size") val size: Long = 0L,
    @Json(name = "download_count") val downloadCount: Int = 0,
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    @Json(name = "updated_at") val updatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "tag_name") val tagName: String = "",
    @Json(name = "name") val name: String? = null,
    @Json(name = "body") val body: String? = null,
    @Json(name = "draft") val draft: Boolean = false,
    @Json(name = "prerelease") val prerelease: Boolean = false,
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "published_at") val publishedAt: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "assets") val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ApkAsset(
    val id: Long,
    val fileName: String,
    val sizeBytes: Long,
    val downloadCount: Int,
    val downloadUrl: String,
    val updatedAt: String,
)

@JsonClass(generateAdapter = true)
data class AppRelease(
    val id: Long,
    val tagName: String,
    val title: String,
    val changelog: String,
    val isPrerelease: Boolean,
    val publishedAt: String,
    val htmlUrl: String,
    val apkAssets: List<ApkAsset>,
) {
    val hasApk: Boolean get() = apkAssets.isNotEmpty()
    val primaryApk: ApkAsset? get() = apkAssets.firstOrNull()
}

@JsonClass(generateAdapter = true)
data class AxisAppEntry(
    val repoId: Long,
    val name: String,
    val displayName: String,
    val ownerLogin: String,
    val ownerAvatarUrl: String,
    val description: String,
    val repoUrl: String,
    val language: String,
    val stars: Int,
    val forks: Int,
    val updatedAt: String,
    val topics: List<String>,
    val isArchived: Boolean,
    val releases: List<AppRelease>,
) {
    val latestRelease: AppRelease? get() = releases.firstOrNull()
    val latestApkRelease: AppRelease? get() = releases.firstOrNull { it.hasApk }
    val latestExperimentalApkRelease: AppRelease?
        get() = releases.firstOrNull { it.hasApk && it.isPrerelease }
    val latestStableApkRelease: AppRelease?
        get() = releases.firstOrNull { it.hasApk && !it.isPrerelease }
    val hasAnyApk: Boolean get() = latestApkRelease != null
    val hasExperimentalApk: Boolean get() = latestExperimentalApkRelease != null
    val hasStableApk: Boolean get() = latestStableApkRelease != null
    val totalApkDownloads: Int
        get() = releases.sumOf { release -> release.apkAssets.sumOf { it.downloadCount } }
}

@JsonClass(generateAdapter = true)
data class ApiRateLimitInfo(
    val limit: Int = 60,
    val remaining: Int = 60,
    val resetEpochSeconds: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class CatalogSyncSnapshot(
    val owner: String,
    val syncedAtMillis: Long,
    val apps: List<AxisAppEntry>,
    val rateLimit: ApiRateLimitInfo = ApiRateLimitInfo(),
)

@JsonClass(generateAdapter = true)
data class HandoffRecord(
    val id: String,
    val assetId: Long = 0L,
    val repoName: String,
    val displayName: String,
    val tagName: String,
    val apkFileName: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val localFilePath: String? = null,
    val isPrerelease: Boolean,
    val timestampMillis: Long,
)

@JsonClass(generateAdapter = true)
data class RepoPackageLink(
    val repoName: String,
    val packageName: String,
    val lastInstalledTag: String = "",
    val lastInstalledVersionCode: Long = 0L,
    val lastInstalledVersionName: String = "",
)
