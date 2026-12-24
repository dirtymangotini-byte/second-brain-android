package com.dirtymangotini.secondbrain.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {

    private val releaseJson = """
        {
          "tag_name": "v0.2.0",
          "name": "Second Brain 0.2.0",
          "html_url": "https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/v0.2.0",
          "body": "Version 0.2.0 · build 77\n\nWhat changed: links and share capture.",
          "assets": [
            {"name": "other.txt", "browser_download_url": "https://example.com/other.txt"},
            {"name": "second-brain-0.2.0-debug.apk", "browser_download_url": "https://example.com/second-brain-0.2.0-debug.apk"}
          ]
        }
    """.trimIndent()

    private fun info(version: String, build: Int) = UpdateInfo(
        versionName = version,
        buildNumber = build,
        notes = "notes",
        apkUrl = "https://example.com/second-brain.apk",
        releaseUrl = "https://example.com/release"
    )

    private fun release(tag: String, version: String, build: Int, asset: String = "second-brain-$version-debug.apk") = """
        {
          "tag_name": "$tag",
          "html_url": "https://github.com/dirtymangotini-byte/second-brain-android/releases/tag/$tag",
          "body": "Version $version · build $build\n\nNotes for $tag.",
          "assets": [
            {"name": "$asset", "browser_download_url": "https://example.com/$asset"}
          ]
        }
    """.trimIndent()

    @Test
    fun parsesVersionMarkerNotesAndVersionedAsset() {
        val parsed = UpdateCheck.parseReleaseJson(releaseJson)
        assertNotNull(parsed)
        parsed!!
        assertEquals("0.2.0", parsed.versionName)
        assertEquals(77, parsed.buildNumber)
        assertEquals("https://example.com/second-brain-0.2.0-debug.apk", parsed.apkUrl)
        assertEquals("What changed: links and share capture.", parsed.notes)
        assertTrue(parsed.releaseUrl.contains("/v0.2.0"))
        assertEquals("0.2.0-77", parsed.key)
    }

    @Test
    fun assetAndTagNamesUseTheSecondBrainPattern() {
        assertEquals("second-brain-0.1.0-debug.apk", UpdateCheck.assetNameFor("0.1.0"))
        assertEquals("second-brain-2.0.1-debug.apk", UpdateCheck.assetNameFor("v2.0.1"))
        assertEquals("v0.1.0", UpdateCheck.releaseTagFor("0.1.0"))
        assertEquals("v2.0.1", UpdateCheck.releaseTagFor("v2.0.1"))
    }

    @Test
    fun exactAssetIsPreferredAndOtherVersionedAssetIsAFallback() {
        val both = releaseJson.replace(
            """{"name": "other.txt", "browser_download_url": "https://example.com/other.txt"},""",
            """{"name": "second-brain-0.1.0-debug.apk", "browser_download_url": "https://example.com/old.apk"},
               {"name": "other.txt", "browser_download_url": "https://example.com/other.txt"},"""
        )
        assertEquals("https://example.com/second-brain-0.2.0-debug.apk", UpdateCheck.parseReleaseJson(both)?.apkUrl)

        val renamed = releaseJson.replace("second-brain-0.2.0-debug.apk", "second-brain-0.3.0-debug.apk")
        assertEquals("https://example.com/second-brain-0.3.0-debug.apk", UpdateCheck.parseReleaseJson(renamed)?.apkUrl)
    }

    @Test
    fun rejectsMissingAssetMissingMarkerAndBadJson() {
        assertNull(UpdateCheck.parseReleaseJson(releaseJson.replace("second-brain-0.2.0-debug.apk", "willow-0.2.0-debug.apk")))
        assertNull(UpdateCheck.parseReleaseJson(releaseJson.replace("Version 0.2.0 · build 77", "No version here")))
        assertNull(UpdateCheck.parseReleaseJson("not json"))
    }

    @Test
    fun cleanNotesRemovesOnlyTheMarkerAndHasAFallback() {
        assertEquals("Just a note.", UpdateCheck.cleanNotes("Version 0.2.0 · build 77\n\nJust a note."))
        assertEquals("A new version of Second Brain is ready.", UpdateCheck.cleanNotes("Version 0.2.0 · build 77\n"))
    }

    @Test
    fun isNewerComparesVersionNameThenBuildNumber() {
        assertTrue(UpdateCheck.isNewer(info("0.2.0", 1), localVersion = "0.1.0", localBuild = 50))
        assertTrue(UpdateCheck.isNewer(info("0.2.0", 43), localVersion = "0.2.0", localBuild = 42))
        assertFalse(UpdateCheck.isNewer(info("0.2.0", 42), localVersion = "0.2.0", localBuild = 42))
        assertFalse(UpdateCheck.isNewer(info("0.2.0", 41), localVersion = "0.2.0", localBuild = 42))
        assertFalse(UpdateCheck.isNewer(info("0.1.0", 99), localVersion = "0.2.0", localBuild = 0))
        assertTrue(UpdateCheck.isNewer(info("1.0.0", 0), localVersion = "0.9.9", localBuild = 999))
    }

    @Test
    fun compareVersionsHandlesDifferentLengths() {
        assertEquals(0, UpdateCheck.compareVersions("1.2", "1.2.0"))
        assertTrue(UpdateCheck.compareVersions("1.10.0", "1.9.9") > 0)
        assertTrue(UpdateCheck.compareVersions("v0.1.0", "0.1.1") < 0)
    }

    @Test
    fun parseReleasesPicksTheNewestVersionedReleaseAndIgnoresAndroidLatest() {
        val list = """
            [
              ${release("android-latest", "0.2.0", 999, "second-brain-0.2.0-debug.apk")},
              ${release("v0.1.0", "0.1.0", 10)},
              ${release("v0.2.0", "0.2.0", 20)}
            ]
        """.trimIndent()
        val parsed = UpdateCheck.parseReleasesJson(list)
        assertEquals("0.2.0", parsed?.versionName)
        assertEquals(20, parsed?.buildNumber)
        assertEquals("https://example.com/second-brain-0.2.0-debug.apk", parsed?.apkUrl)
    }

    @Test
    fun parseReleasesSelectsTheHighestBuildWithinTheSameVersion() {
        val list = """
            [
              ${release("v0.2.0", "0.2.0", 20)},
              ${release("v0.2.1", "0.2.1", 3)},
              ${release("android-latest", "0.2.1", 500)}
            ]
        """.trimIndent()
        val parsed = UpdateCheck.parseReleasesJson(list)
        assertEquals("0.2.1", parsed?.versionName)
    }

    @Test
    fun parseReleasesFallsBackToAndroidLatestOnlyWhenNoVersionedReleaseExists() {
        val list = "[${release("android-latest", "0.1.0", 12)}]"
        val parsed = UpdateCheck.parseReleasesJson(list)
        assertEquals("0.1.0", parsed?.versionName)
        assertEquals(12, parsed?.buildNumber)
        assertNull(UpdateCheck.parseReleasesJson("[]"))
        assertNull(UpdateCheck.parseReleasesJson("not json"))
    }
}
