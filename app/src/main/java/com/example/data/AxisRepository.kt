package com.example.data

import android.content.Context
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed class SyncResult {
    data class Success(val snapshot: CatalogSyncSnapshot) : SyncResult()
    data class Failure(
        val message: String,
        val isRateLimited: Boolean = false,
        val rateLimit: ApiRateLimitInfo? = null,
    ) : SyncResult()
}

class AxisRepository(
    private val context: Context,
    private val api: GitHubApiService,
    moshi: Moshi,
) {
    private val cacheFile: File
        get() = File(context.filesDir, CACHE_FILE_NAME)

    private val snapshotAdapter = moshi.adapter(CatalogSyncSnapshot::class.java)

    private val registryClient = okhttp3.OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()


    suspend fun loadCachedCatalog(expectedOwner: String): CatalogSyncSnapshot? =
        withContext(Dispatchers.IO) {
            if (!cacheFile.exists()) return@withContext null
            runCatching {
                val json = cacheFile.readText()
                val snapshot = snapshotAdapter.fromJson(json)
                if (snapshot?.owner.equals(expectedOwner, ignoreCase = true)) snapshot else null
            }.getOrNull()
        }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        if (cacheFile.exists()) {
            cacheFile.delete()
        }
    }

    suspend fun syncCatalog(
        owner: String,
        personalAccessToken: String = "",
    ): SyncResult = withContext(Dispatchers.IO) {
        // The public registry is only authoritative for the IO Technologies catalog.
        if (owner.equals("IOTechnologies1995", ignoreCase = true)) {
            val registry = try {
                val request = okhttp3.Request.Builder()
                    .url("https://raw.githubusercontent.com/IOTechnologies1995/AXIS-Registry/main/catalog.json")
                    .header("Cache-Control", "no-cache")
                    .build()
                registryClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) null else {
                        val body = response.body?.string()
                        val snapshot = body?.let { snapshotAdapter.fromJson(it) }
                        snapshot?.takeIf {
                            it.owner.equals(owner, ignoreCase = true) &&
                                it.apps.isNotEmpty() && it.apps.any { app -> app.hasAnyApk } &&
                                System.currentTimeMillis() - it.syncedAtMillis in 0L..7_200_000L
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (registry != null) {
                runCatching { cacheFile.writeText(snapshotAdapter.toJson(registry)) }
                return@withContext SyncResult.Success(registry)
            }
        }

        val authHeader = personalAccessToken.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { "Bearer $it" }

        try {
            val reposResponse = api.getUserRepositories(
                username = owner,
                authorization = authHeader,
            )

            val latestRateLimit = AtomicReference(extractRateLimit(reposResponse.headers()))

            if (!reposResponse.isSuccessful) {
                val code = reposResponse.code()
                val isRateLimited = code == 403 || code == 429
                val message = when (code) {
                    404 -> "GitHub account '$owner' was not found."
                    401 -> "GitHub token was rejected (401). Verify or remove it in Node settings."
                    403, 429 -> "GitHub API rate limit reached. Add a personal token in Node settings or retry after reset."
                    else -> "GitHub API error ($code). Unable to sync repositories."
                }
                return@withContext SyncResult.Failure(
                    message = message,
                    isRateLimited = isRateLimited,
                    rateLimit = latestRateLimit.get(),
                )
            }

            val repos = reposResponse.body().orEmpty()
            val semaphore = Semaphore(permits = 2)
            val cached = loadCachedCatalog(owner)?.apps.orEmpty().associateBy { it.repoId }
            val failure = AtomicReference<SyncResult.Failure?>(null)

            val entries = coroutineScope {
                repos.map { repo ->
                    async {
                        semaphore.withPermit {
                            val releasesResult = if (failure.get() != null) null else try {
                                api.getRepositoryReleases(
                                    owner = repo.owner.login.ifBlank { owner },
                                    repo = repo.name,
                                    authorization = authHeader,
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                failure.compareAndSet(null, SyncResult.Failure("Release sync failed: ${e.localizedMessage ?: "network error"}. Cached catalog retained."))
                                null
                            }

                            if (releasesResult != null) {
                                extractRateLimit(releasesResult.headers())?.let { info ->
                                    latestRateLimit.updateAndGet { old ->
                                        if (old == null || info.remaining <= old.remaining) info else old
                                    }
                                }
                                if (!releasesResult.isSuccessful) {
                                    val code = releasesResult.code()
                                    val limited = code == 429 || (code == 403 && (releasesResult.headers()["X-RateLimit-Remaining"] == "0" || releasesResult.headers()["Retry-After"] != null))
                                    failure.compareAndSet(null, SyncResult.Failure(
                                        message = if (limited) "GitHub release rate limit reached. Add a token in Node settings or retry after reset. Cached catalog retained."
                                            else "GitHub release request failed ($code). Cached catalog retained.",
                                        isRateLimited = limited,
                                        rateLimit = latestRateLimit.get(),
                                    ))
                                }
                            }

                            val releaseDtos = if (releasesResult?.isSuccessful == true) {
                                releasesResult.body().orEmpty().filterNot { it.draft }
                            } else {
                                emptyList()
                            }

                            val domainReleases = releaseDtos.map { release ->
                                val apkAssets = release.assets
                                    .filter { asset ->
                                        asset.name.endsWith(".apk", ignoreCase = true) ||
                                            asset.contentType.equals(
                                                "application/vnd.android.package-archive",
                                                ignoreCase = true
                                            )
                                    }
                                    .map { asset ->
                                        ApkAsset(
                                            id = asset.id,
                                            fileName = asset.name,
                                            sizeBytes = asset.size,
                                            downloadCount = asset.downloadCount,
                                            downloadUrl = asset.browserDownloadUrl,
                                            updatedAt = asset.updatedAt,
                                        )
                                    }

                                AppRelease(
                                    id = release.id,
                                    tagName = release.tagName.ifBlank { "build" },
                                    title = release.name?.takeIf { it.isNotBlank() } ?: release.tagName,
                                    changelog = release.body.orEmpty().trim(),
                                    isPrerelease = release.prerelease,
                                    publishedAt = release.publishedAt ?: release.createdAt,
                                    htmlUrl = release.htmlUrl,
                                    apkAssets = apkAssets,
                                )
                            }

                            AxisAppEntry(
                                repoId = repo.id,
                                name = repo.name,
                                displayName = formatRepoDisplayName(repo.name),
                                ownerLogin = repo.owner.login.ifBlank { owner },
                                ownerAvatarUrl = repo.owner.avatarUrl,
                                description = repo.description.orEmpty().trim(),
                                repoUrl = repo.htmlUrl,
                                language = repo.language.orEmpty(),
                                stars = repo.stargazersCount,
                                forks = repo.forksCount,
                                updatedAt = repo.pushedAt ?: repo.updatedAt,
                                topics = repo.topics,
                                isArchived = repo.archived,
                                releases = if (releasesResult?.isSuccessful == true) domainReleases else cached[repo.id]?.releases.orEmpty(),
                            )
                        }
                    }
                }.awaitAll()
            }

            failure.get()?.let { return@withContext it }

            // Sort APK-bearing repositories first, then most recently updated
            val ordered = entries.sortedWith(
                compareByDescending<AxisAppEntry> { it.hasAnyApk }
                    .thenByDescending { it.latestApkRelease?.publishedAt ?: it.updatedAt }
            )

            val snapshot = CatalogSyncSnapshot(
                owner = owner,
                syncedAtMillis = System.currentTimeMillis(),
                apps = ordered,
                rateLimit = latestRateLimit.get() ?: ApiRateLimitInfo(),
            )

            runCatching {
                cacheFile.writeText(snapshotAdapter.toJson(snapshot))
            }

            SyncResult.Success(snapshot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            SyncResult.Failure(
                message = "Network unavailable. Check your connection and retry sync.",
                isRateLimited = false,
            )
        } catch (e: Exception) {
            SyncResult.Failure(
                message = e.localizedMessage ?: "Unexpected error syncing GitHub catalog.",
                isRateLimited = false,
            )
        }
    }

    private fun extractRateLimit(headers: okhttp3.Headers): ApiRateLimitInfo? {
        val limit = headers["X-RateLimit-Limit"]?.toIntOrNull() ?: return null
        val remaining = headers["X-RateLimit-Remaining"]?.toIntOrNull() ?: return null
        val reset = headers["X-RateLimit-Reset"]?.toLongOrNull() ?: 0L
        return ApiRateLimitInfo(limit = limit, remaining = remaining, resetEpochSeconds = reset)
    }

    companion object {
        private const val CACHE_FILE_NAME = "axis_catalog_cache.json"
    }
}

fun formatRepoDisplayName(rawName: String): String {
    return rawName
        .replace('-', ' ')
        .replace('_', ' ')
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
            if (word.length <= 3 && word.all { it.isUpperCase() || it.isDigit() }) {
                word
            } else {
                word.replaceFirstChar { it.uppercase() }
            }
        }
        .ifBlank { rawName }
}
