package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object AxisFormatters {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatCompactCount(count: Int): String {
        return when {
            count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
            else -> count.toString()
        }
    }

    fun formatRelativeIsoDate(isoString: String): String {
        if (isoString.isBlank()) return "—"
        val epochMillis = parseIsoToMillis(isoString) ?: return isoString.take(10)
        return formatRelativeMillis(epochMillis)
    }

    fun formatRelativeMillis(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "Never"
        val diffSeconds = (System.currentTimeMillis() - timestampMillis) / 1000L
        return when {
            diffSeconds < 60 -> "Just now"
            diffSeconds < 3600 -> "${diffSeconds / 60}m ago"
            diffSeconds < 86_400 -> "${diffSeconds / 3600}h ago"
            diffSeconds < 86_400 * 30 -> "${diffSeconds / 86_400}d ago"
            else -> {
                val formatter = SimpleDateFormat("MMM d, yyyy", Locale.US)
                formatter.format(Date(timestampMillis))
            }
        }
    }

    fun formatAbsoluteDate(isoString: String): String {
        val millis = parseIsoToMillis(isoString) ?: return isoString.take(10)
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))
    }

    fun parseIsoToMillis(isoString: String): Long? {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        )
        for (pattern in patterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { sdf.parse(isoString)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun cleanChangelogMarkdown(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { line ->
                line.trimEnd()
                    .replace(Regex("^#{1,6}\\s+"), "▸ ")
                    .replace(Regex("^[-*]\\s+"), "• ")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
            }
            .trim()
    }

    fun monogramFor(repoName: String): String {
        val parts = repoName
            .replace('-', ' ')
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
            parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase(Locale.US)
            else -> repoName.take(2).uppercase(Locale.US).ifBlank { "AX" }
        }
    }

    fun accentVariantFor(repoName: String): Int = abs(repoName.hashCode()) % 3
}

object AxisIntents {

    fun openExternalUrl(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareBuildLink(context: Context, title: String, tagName: String, url: String): Boolean {
        return runCatching {
            val shareText = "$title ($tagName) via AXIS:\n$url"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "$title $tagName")
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            val chooser = Intent.createChooser(intent, "Share build link").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
