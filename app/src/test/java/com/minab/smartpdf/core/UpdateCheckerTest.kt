package com.minab.smartpdf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun isNewerVersion_handlesSemVerAndPrereleases() {
        assertTrue(UpdateChecker.isNewerVersion("v0.1.2-beta", "0.1.1-beta"))
        assertTrue(UpdateChecker.isNewerVersion("v0.2.0", "0.2.0-beta"))
        assertTrue(UpdateChecker.isNewerVersion("v1.0.0", "0.9.9"))
        assertFalse(UpdateChecker.isNewerVersion("v0.1.2-beta", "0.1.2-beta"))
        assertFalse(UpdateChecker.isNewerVersion("v0.1.1-beta", "0.1.2-beta"))
        assertFalse(UpdateChecker.isNewerVersion("v0.2.0-beta", "0.2.0"))
    }

    @Test
    fun parseReleasesJson_picksHighestNonDraftReleaseAndApkAsset() {
        val json = """
            [
              {
                "tag_name": "v0.1.1-beta",
                "name": "v0.1.1-beta",
                "draft": false,
                "prerelease": true,
                "html_url": "https://github.com/meiyou313/Minab-Smart-PDF-Reader/releases/tag/v0.1.1-beta",
                "body": "Older beta",
                "assets": []
              },
              {
                "tag_name": "v0.1.2-beta",
                "name": "Minab Smart PDF Reader v0.1.2-beta",
                "draft": false,
                "prerelease": true,
                "html_url": "https://github.com/meiyou313/Minab-Smart-PDF-Reader/releases/tag/v0.1.2-beta",
                "body": "- Fixed PDF loading",
                "assets": [
                  {
                    "name": "Minab-Smart-PDF-Reader-v0.1.2-beta.apk",
                    "browser_download_url": "https://github.com/meiyou313/Minab-Smart-PDF-Reader/releases/download/v0.1.2-beta/Minab-Smart-PDF-Reader-v0.1.2-beta.apk"
                  }
                ]
              }
            ]
        """.trimIndent()

        val rel = UpdateChecker.parseReleasesJson(json)
        assertNotNull(rel)
        assertEquals("v0.1.2-beta", rel?.tagName)
        assertTrue(rel?.apkDownloadUrl?.endsWith(".apk") == true)
    }
}
