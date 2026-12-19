package com.example.core

import android.net.Uri
import java.io.File

object SafeWebUtils {
    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
            else -> "https://$trimmed"
        }
        return withScheme
    }

    fun isSafeHttpUrl(url: String): Boolean {
        val parsed = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return false
        }
        val scheme = parsed.scheme?.lowercase()
        val host = parsed.host
        return (scheme == "https" || scheme == "http") && !host.isNullOrBlank()
    }

    fun extractHost(url: String): String {
        return try {
            Uri.parse(normalizeUrl(url)).host?.removePrefix("www.") ?: url
        } catch (_: Exception) {
            url
        }
    }

    fun buildTrackingUrl(baseUrl: String, utmSource: String, campaignName: String, countryCode: String): String {
        val normalized = normalizeUrl(baseUrl)
        if (!isSafeHttpUrl(normalized)) return normalized
        return try {
            val builder = Uri.parse(normalized).buildUpon()
            val cleanSource = utmSource.trim().ifBlank { "smartlink" }
            val cleanCampaign = campaignName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            builder.appendQueryParameter("utm_source", cleanSource)
            builder.appendQueryParameter("utm_medium", "smartlink")
            if (cleanCampaign.isNotBlank()) builder.appendQueryParameter("utm_campaign", cleanCampaign)
            if (countryCode.isNotBlank()) builder.appendQueryParameter("geo", countryCode.uppercase())
            builder.build().toString()
        } catch (_: Exception) {
            normalized
        }
    }

    /**
     * Strictly passive, read-only DOM metadata extractor for QA inspection.
     * Does NOT click links, ads, CTAs, or trigger navigation.
     */
    const val PASSIVE_METADATA_JS = """
        (function() {
          try {
            var title = document.title || '';
            var descEl = document.querySelector('meta[name="description"]');
            var desc = descEl ? (descEl.getAttribute('content') || '') : '';
            var canonicalEl = document.querySelector('link[rel="canonical"]');
            var canonical = canonicalEl ? (canonicalEl.getAttribute('href') || '') : '';
            var viewportEl = document.querySelector('meta[name="viewport"]');
            var hasViewport = !!viewportEl;
            var links = document.querySelectorAll('a').length;
            var imgs = document.querySelectorAll('img');
            var brokenImgs = 0;
            for (var i = 0; i < imgs.length; i++) {
              if (!imgs[i].complete || imgs[i].naturalWidth === 0) brokenImgs++;
            }
            return JSON.stringify({
              title: title.slice(0, 200),
              description: desc.slice(0, 240),
              canonical: canonical.slice(0, 240),
              hasViewport: hasViewport,
              linksCount: links,
              imagesCount: imgs.length,
              brokenImages: brokenImgs,
              scrollHeight: document.body ? document.body.scrollHeight : 0
            });
          } catch (e) {
            return JSON.stringify({ error: String(e) });
          }
        })();
    """

    const val SAFE_QA_SCROLL_JS = """
        (function(px) {
          try {
            var maxScroll = Math.max(0, (document.body ? document.body.scrollHeight : 0) - window.innerHeight);
            var nextY = window.scrollY + px;
            if (maxScroll > 0 && nextY >= maxScroll) { nextY = 0; }
            window.scrollTo({ top: nextY, behavior: 'smooth' });
            return nextY;
          } catch (e) { return 0; }
        })(%d);
    """

    fun directorySizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        dir.listFiles()?.forEach { child ->
            total += directorySizeBytes(child)
        }
        return total
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)} KB"
        else -> "${"%.2f".format(bytes / (1024.0 * 1024.0))} MB"
    }
}
