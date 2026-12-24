package com.dirtymangotini.secondbrain.updates

import org.json.JSONArray
import org.json.JSONObject

/** Details of the newest published APK from a versioned GitHub release. */
data class UpdateInfo(
    val versionName: String,
    val buildNumber: Int,
    val notes: String,
    val apkUrl: String,
    val releaseUrl: String
) {
    /** Used to remember a dismissed update for this version and build. */
    val key: String get() = "$versionName-$buildNumber"
}

/**
 * Pure update logic, adapted from Willow's UpdateCheck. Reads GitHub release JSON and
 * compares versions. No Android or network code lives here.
 *
 * Each app version has its own release tagged `v<version>`. The check reads the release
 * list, picks the newest versioned release, and compares its version name and build number
 * with the installed app. The `android-latest` release is ignored when a versioned release
 * exists; it stays as a catch-up page for older installs.
 */
object UpdateCheck {

    const val REPO = "dirtymangotini-byte/second-brain-android"
    const val RELEASE_TAG = "android-latest"
    const val RELEASES_API_URL = "https://api.github.com/repos/$REPO/releases?per_page=30"

    private val VERSIONED_ASSET = Regex("""^second-brain-.*-debug\.apk$""", RegexOption.IGNORE_CASE)

    private val VERSION_MARKER = Regex(
        """Version\s+(\d+(?:\.\d+)*)\s*[·•|,-]?\s*build\s+(\d+)""",
        RegexOption.IGNORE_CASE
    )

    /** The versioned APK file name for [versionName], for example `second-brain-0.1.0-debug.apk`. */
    fun assetNameFor(versionName: String): String =
        "second-brain-${versionName.trim().removePrefix("v")}-debug.apk"

    /** The release tag for [versionName], for example `v0.1.0`. */
    fun releaseTagFor(versionName: String): String =
        "v${versionName.trim().removePrefix("v")}"

    /**
     * Reads one release JSON object. The release body must hold the marker line written by
     * the GitHub Actions workflow, for example "Version 0.1.0 · build 12".
     */
    fun parseReleaseJson(json: String): UpdateInfo? = runCatching {
        parseReleaseObject(JSONObject(json))
    }.getOrNull()

    private fun parseReleaseObject(root: JSONObject): UpdateInfo? {
        val body = root.optString("body")
        val match = VERSION_MARKER.find(body) ?: return null
        val version = match.groupValues[1]
        val build = match.groupValues[2].toIntOrNull() ?: return null
        val assets = root.optJSONArray("assets")
        val candidates = ArrayList<Pair<String, String>>()
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name.isNotBlank() && url.isNotBlank()) candidates += name to url
            }
        }
        val expected = assetNameFor(version)
        val url = candidates.firstOrNull { it.first == expected }?.second
            ?: candidates.firstOrNull { VERSIONED_ASSET.matches(it.first) }?.second
            ?: return null
        return UpdateInfo(
            versionName = version,
            buildNumber = build,
            notes = cleanNotes(body),
            apkUrl = url,
            releaseUrl = root.optString("html_url")
        )
    }

    /** Reads the releases list and returns the newest versioned release. */
    fun parseReleasesJson(json: String): UpdateInfo? = runCatching {
        val list = JSONArray(json)
        val parsed = ArrayList<Pair<String, UpdateInfo>>()
        for (i in 0 until list.length()) {
            val obj = list.optJSONObject(i) ?: continue
            val tag = obj.optString("tag_name")
            val info = parseReleaseObject(obj) ?: continue
            parsed += tag to info
        }
        if (parsed.isEmpty()) return null
        val versioned = parsed.filter { (tag, info) ->
            tag.startsWith("v") && compareVersions(info.versionName, tag.removePrefix("v")) == 0
        }
        val pool = versioned.ifEmpty { parsed }
        pool.reduceOrNull { best, next ->
            if (compareReleaseOrder(next.second, best.second) > 0) next else best
        }?.second
    }.getOrNull()

    /** Compares two releases by version name first, then by build number. */
    fun compareReleaseOrder(a: UpdateInfo, b: UpdateInfo): Int {
        val cmp = compareVersions(a.versionName, b.versionName)
        return if (cmp != 0) cmp else a.buildNumber.compareTo(b.buildNumber)
    }

    /** Release notes without the version marker line. */
    fun cleanNotes(body: String): String =
        body.lines()
            .filterNot { VERSION_MARKER.containsMatchIn(it) }
            .joinToString("\n")
            .trim()
            .ifBlank { "A new version of Second Brain is ready." }

    /** Turns "1.2.3" into [1, 2, 3]. A leading "v" is allowed. */
    fun parseVersion(version: String): List<Int> =
        version.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }

    /** Compares dotted versions. Returns a negative number, zero or a positive number. */
    fun compareVersions(remote: String, local: String): Int {
        val a = parseVersion(remote)
        val b = parseVersion(local)
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val diff = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0)
            if (diff != 0) return diff
        }
        return 0
    }

    /**
     * True when the release is newer than the installed app. A newer version name wins.
     * For the same version, a higher remote build number is an update.
     */
    fun isNewer(remote: UpdateInfo, localVersion: String, localBuild: Int): Boolean {
        val cmp = compareVersions(remote.versionName, localVersion)
        if (cmp != 0) return cmp > 0
        return remote.buildNumber > localBuild
    }
}
