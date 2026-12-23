package eu.kanade.tachiyomi.extension

import eu.kanade.tachiyomi.extension.ExtensionManager.Companion.withStatusFrom
import eu.kanade.tachiyomi.extension.model.ContentWarning
import eu.kanade.tachiyomi.extension.model.Extension
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExtensionStatusTest {

    private val installed = Extension.Installed(
        name = "Source",
        pkgName = "extension.source",
        versionName = "1.6.1",
        versionCode = 1,
        libVersion = 1.6,
        lang = "en",
        contentWarning = ContentWarning.SAFE,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        isShared = true,
    )

    private fun available(versionCode: Long, libVersion: Double = 1.6) = Extension.Available(
        name = "Source",
        pkgName = "extension.source",
        versionName = "$libVersion.$versionCode",
        versionCode = versionCode,
        libVersion = libVersion,
        lang = "en",
        contentWarning = ContentWarning.SAFE,
        apkName = "source.apk",
        iconUrl = "",
        sources = emptyList(),
        repoUrl = "https://repo",
        apkUrl = "https://repo/source.apk",
    )

    @Test
    fun `a newer version is an update`() {
        val result = installed.withStatusFrom(available(2))

        assertTrue(result.hasUpdate)
        assertEquals("https://repo/source.apk", result.apkUrl)
    }

    @Test
    fun `the same version isn't an update`() {
        assertFalse(installed.copy(hasUpdate = true).withStatusFrom(available(1)).hasUpdate)
    }

    @Test
    fun `an extension gone from its repo is obsolete and has nothing to update to`() {
        val result = installed.copy(hasUpdate = true).withStatusFrom(null)

        assertTrue(result.isObsolete)
        assertFalse(result.hasUpdate)
    }

    @Test
    fun `an extension that's back in its repo isn't obsolete anymore`() {
        val result = installed.withStatusFrom(null).withStatusFrom(available(2))

        assertFalse(result.isObsolete)
        assertTrue(result.hasUpdate)
    }
}
