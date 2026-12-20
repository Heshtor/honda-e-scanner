package cz.helicode.hondaescanner

import cz.helicode.hondaescanner.data.update.AppUpdateManager
import cz.helicode.hondaescanner.data.update.ReleaseAssetCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateManagerTest {

    @Test
    fun isNewerVersion_handlesSemanticVersionsAndPrefixes() {
        assertTrue(AppUpdateManager.isNewerVersion("2.1.0", "2.2.0"))
        assertTrue(AppUpdateManager.isNewerVersion("2.2.0", "v2.2.1"))
        assertTrue(AppUpdateManager.isNewerVersion("2.9.0", "v2.10.0"))
        assertTrue(AppUpdateManager.isNewerVersion("1.0.0", "2.2.0"))
        assertTrue(AppUpdateManager.isNewerVersion("2.2", "2.2.1"))

        assertFalse(AppUpdateManager.isNewerVersion("2.2.0", "2.2.0"))
        assertFalse(AppUpdateManager.isNewerVersion("2.2.0", "v2.2.0"))
        assertFalse(AppUpdateManager.isNewerVersion("2.2.0", "2.1.9"))
        assertFalse(AppUpdateManager.isNewerVersion("3.0.0", "2.9.9"))
        assertFalse(AppUpdateManager.isNewerVersion("2.2.0-debug", "2.2.0"))
        assertFalse(AppUpdateManager.isNewerVersion("2.2.0", "2.2"))
        assertFalse(AppUpdateManager.isNewerVersion("invalid", "2.2.0"))
    }

    @Test
    fun selectApkAsset_picksOfficialHondaEScannerApkAndRejectsUntrustedUrls() {
        val officialUrl = "https://github.com/Heshtor/honda-e-scanner/releases/download/v2.3.0/HondaEScanner.apk"
        val spoofedUrl = "https://evil.example.com/HondaEScanner.apk"

        val selected = AppUpdateManager.selectApkAsset(
            listOf(
                ReleaseAssetCandidate("checksums.txt", "https://github.com/Heshtor/honda-e-scanner/releases/download/v2.3.0/checksums.txt", 128),
                ReleaseAssetCandidate("HondaEScanner.apk", spoofedUrl, 5_000_000),
                ReleaseAssetCandidate("HondaEScanner.apk", officialUrl, 5_200_000)
            )
        )
        assertEquals(officialUrl, selected?.downloadUrl)

        val rejected = AppUpdateManager.selectApkAsset(
            listOf(ReleaseAssetCandidate("HondaEScanner.apk", spoofedUrl, 5_000_000))
        )
        assertNull(rejected)
    }

    @Test
    fun formatReleaseNotes_preservesMarkdownAndNormalizesLineEndings() {
        val raw = "## 🚀 What's New in v2.3.0\r\n\r\n\r\n\r\n### 🔋 Battery\r\n- **192 cells:** Reads `DA01` and `DA16`.\r\n* *Second* bullet  "

        val formatted = AppUpdateManager.formatReleaseNotes(raw)
        assertFalse(formatted.contains("\r"))
        assertFalse(formatted.contains("\n\n\n"))
        assertTrue(formatted.contains("## 🚀 What's New in v2.3.0"))
        assertTrue(formatted.contains("### 🔋 Battery"))
        assertTrue(formatted.contains("- **192 cells:** Reads `DA01` and `DA16`."))
        assertTrue(formatted.contains("* *Second* bullet"))
    }

    @Test
    fun isValidApkFile_checksSizeAndZipMagicHeader() {
        val validTmp = File.createTempFile("valid_test_", ".apk")
        val badMagicTmp = File.createTempFile("bad_magic_", ".apk")
        try {
            val payload = ByteArray(120_000)
            payload[0] = 0x50
            payload[1] = 0x4B
            payload[2] = 0x03
            payload[3] = 0x04
            validTmp.writeBytes(payload)

            assertTrue(AppUpdateManager.isValidApkFile(validTmp, 120_000L))
            assertFalse(AppUpdateManager.isValidApkFile(validTmp, 120_001L))

            badMagicTmp.writeBytes(ByteArray(120_000) { 'A'.code.toByte() })
            assertFalse(AppUpdateManager.isValidApkFile(badMagicTmp, 120_000L))
        } finally {
            validTmp.delete()
            badMagicTmp.delete()
        }
    }

    @Test
    fun shouldRunAutoCheck_respectsSixHourCooldownAndClockChanges() {
        val interval = AppUpdateManager.AUTO_CHECK_INTERVAL_MS
        val t0 = 1_700_000_000_000L

        // Never checked yet -> should check
        assertTrue(AppUpdateManager.shouldRunAutoCheck(lastCheckMs = 0L, nowMs = t0))
        // Checked 1 hour ago -> skip
        assertFalse(AppUpdateManager.shouldRunAutoCheck(lastCheckMs = t0, nowMs = t0 + 3_600_000L))
        // Checked 5h 59m ago -> skip
        assertFalse(AppUpdateManager.shouldRunAutoCheck(lastCheckMs = t0, nowMs = t0 + interval - 1L))
        // Checked exactly 6h ago -> should check
        assertTrue(AppUpdateManager.shouldRunAutoCheck(lastCheckMs = t0, nowMs = t0 + interval))
        // System clock jumped backwards -> safely allow check
        assertTrue(AppUpdateManager.shouldRunAutoCheck(lastCheckMs = t0, nowMs = t0 - 60_000L))
    }

    @Test
    fun extractTagFromRedirectLocation_parsesGitHubReleaseTag() {
        assertEquals(
            "v2.2.0",
            AppUpdateManager.extractTagFromRedirectLocation(
                "https://github.com/Heshtor/honda-e-scanner/releases/tag/v2.2.0"
            )
        )
        assertEquals(
            "v2.3.1",
            AppUpdateManager.extractTagFromRedirectLocation(
                "/Heshtor/honda-e-scanner/releases/tag/v2.3.1?foo=bar"
            )
        )
        assertNull(AppUpdateManager.extractTagFromRedirectLocation("https://github.com/Heshtor/honda-e-scanner/releases"))
        assertNull(AppUpdateManager.extractTagFromRedirectLocation(null))
    }
}
