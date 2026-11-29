package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.axisDataStore: DataStore<Preferences> by preferencesDataStore(name = "axis_prefs")

data class AxisSettingsSnapshot(
    val githubOwner: String = AxisPreferences.DEFAULT_GITHUB_OWNER,
    val githubToken: String = "",
    val bookmarkedRepos: Set<String> = emptySet(),
    val seenTags: Map<String, String> = emptyMap(),
    val handoffHistory: List<HandoffRecord> = emptyList(),
    val repoPackageLinks: Map<String, RepoPackageLink> = emptyMap(),
)

class AxisPreferences(
    private val context: Context,
    moshi: Moshi,
) {
    private val handoffListAdapter = moshi.adapter<List<HandoffRecord>>(
        Types.newParameterizedType(List::class.java, HandoffRecord::class.java)
    )
    private val seenMapAdapter = moshi.adapter<Map<String, String>>(
        Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
    )
    private val packageLinksAdapter = moshi.adapter<Map<String, RepoPackageLink>>(
        Types.newParameterizedType(Map::class.java, String::class.java, RepoPackageLink::class.java)
    )

    val settingsFlow: Flow<AxisSettingsSnapshot> = context.axisDataStore.data.map { prefs ->
        val owner = prefs[KEY_GITHUB_OWNER]?.takeIf { it.isNotBlank() } ?: DEFAULT_GITHUB_OWNER
        val token = prefs[KEY_GITHUB_TOKEN].orEmpty()
        val bookmarks = prefs[KEY_BOOKMARKS].orEmpty()
        val seenJson = prefs[KEY_SEEN_TAGS]
        val seenTags = if (!seenJson.isNullOrBlank()) {
            runCatching { seenMapAdapter.fromJson(seenJson) }.getOrNull().orEmpty()
        } else {
            emptyMap()
        }
        val historyJson = prefs[KEY_HANDOFF_HISTORY]
        val history = if (!historyJson.isNullOrBlank()) {
            runCatching { handoffListAdapter.fromJson(historyJson) }.getOrNull().orEmpty()
        } else {
            emptyList()
        }
        val linksJson = prefs[KEY_PACKAGE_LINKS]
        val packageLinks = if (!linksJson.isNullOrBlank()) {
            runCatching { packageLinksAdapter.fromJson(linksJson) }.getOrNull().orEmpty()
        } else {
            emptyMap()
        }
        AxisSettingsSnapshot(
            githubOwner = owner,
            githubToken = token,
            bookmarkedRepos = bookmarks,
            seenTags = seenTags,
            handoffHistory = history,
            repoPackageLinks = packageLinks,
        )
    }

    suspend fun setGithubOwner(owner: String) {
        val cleaned = owner.trim().removePrefix("https://github.com/").substringBefore("/").substringBefore("?")
        if (cleaned.isNotBlank()) {
            context.axisDataStore.edit { prefs ->
                prefs[KEY_GITHUB_OWNER] = cleaned
            }
        }
    }

    suspend fun setGithubToken(token: String) {
        context.axisDataStore.edit { prefs ->
            val trimmed = token.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(KEY_GITHUB_TOKEN)
            } else {
                prefs[KEY_GITHUB_TOKEN] = trimmed
            }
        }
    }

    suspend fun toggleBookmark(repoName: String) {
        context.axisDataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS].orEmpty().toMutableSet()
            if (repoName in current) {
                current.remove(repoName)
            } else {
                current.add(repoName)
            }
            prefs[KEY_BOOKMARKS] = current
        }
    }

    suspend fun markTagSeen(repoName: String, tagName: String) {
        context.axisDataStore.edit { prefs ->
            val currentJson = prefs[KEY_SEEN_TAGS]
            val current = if (!currentJson.isNullOrBlank()) {
                runCatching { seenMapAdapter.fromJson(currentJson) }.getOrNull().orEmpty().toMutableMap()
            } else {
                mutableMapOf()
            }
            current[repoName] = tagName
            prefs[KEY_SEEN_TAGS] = seenMapAdapter.toJson(current)
        }
    }

    suspend fun addHandoffRecord(record: HandoffRecord) {
        context.axisDataStore.edit { prefs ->
            val currentJson = prefs[KEY_HANDOFF_HISTORY]
            val current = if (!currentJson.isNullOrBlank()) {
                runCatching { handoffListAdapter.fromJson(currentJson) }.getOrNull().orEmpty().toMutableList()
            } else {
                mutableListOf()
            }
            current.removeAll { it.downloadUrl == record.downloadUrl }
            current.add(0, record)
            val trimmed = current.take(40)
            prefs[KEY_HANDOFF_HISTORY] = handoffListAdapter.toJson(trimmed)
        }
    }

    suspend fun clearHandoffHistory() {
        context.axisDataStore.edit { prefs ->
            prefs.remove(KEY_HANDOFF_HISTORY)
        }
    }

    suspend fun saveRepoPackageLink(link: RepoPackageLink) {
        context.axisDataStore.edit { prefs ->
            val currentJson = prefs[KEY_PACKAGE_LINKS]
            val current = if (!currentJson.isNullOrBlank()) {
                runCatching { packageLinksAdapter.fromJson(currentJson) }.getOrNull().orEmpty().toMutableMap()
            } else {
                mutableMapOf()
            }
            current[link.repoName] = link
            prefs[KEY_PACKAGE_LINKS] = packageLinksAdapter.toJson(current)
        }
    }

    suspend fun removeRepoPackageLink(repoName: String) {
        context.axisDataStore.edit { prefs ->
            val currentJson = prefs[KEY_PACKAGE_LINKS]
            val current = if (!currentJson.isNullOrBlank()) {
                runCatching { packageLinksAdapter.fromJson(currentJson) }.getOrNull().orEmpty().toMutableMap()
            } else {
                mutableMapOf()
            }
            current.remove(repoName)
            prefs[KEY_PACKAGE_LINKS] = packageLinksAdapter.toJson(current)
        }
    }

    companion object {
        const val DEFAULT_GITHUB_OWNER = "IOTechnologies1995"
        private val KEY_GITHUB_OWNER = stringPreferencesKey("github_owner")
        private val KEY_GITHUB_TOKEN = stringPreferencesKey("github_token")
        private val KEY_BOOKMARKS = stringSetPreferencesKey("bookmarked_repos")
        private val KEY_SEEN_TAGS = stringPreferencesKey("seen_release_tags")
        private val KEY_HANDOFF_HISTORY = stringPreferencesKey("handoff_history")
        private val KEY_PACKAGE_LINKS = stringPreferencesKey("repo_package_links")
    }
}
