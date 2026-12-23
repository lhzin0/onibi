package eu.kanade.tachiyomi.data.updater

import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.network.NetworkHelper
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class AppUpdateCheckerTest {
    private lateinit var appUpdateChecker: AppUpdateChecker

    @BeforeEach
    fun setup() {
        val json = mockk<Json>()
        val network = mockk<NetworkHelper>()
        val preferences = mockk<PreferencesHelper>()

        appUpdateChecker = AppUpdateChecker(json, network, preferences)
    }

    @Test
    fun `No release published yet is not an error`() = runTest {
        var url = ""
        val client = OkHttpClient.Builder().addInterceptor {
            url = it.request().url.toString()
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(404).message("Not Found").build()
        }.build()
        val network = mockk<NetworkHelper> { every { this@mockk.client } returns client }
        val preferences = mockk<PreferencesHelper> { every { checkForBetas().get() } returns false }

        val result = AppUpdateChecker(mockk(), network, preferences).checkForUpdate(mockk(), isUserPrompt = true)

        assertEquals(AppUpdateResult.NoNewUpdate, result)
        assertEquals("https://api.github.com/repos/lhzin0/onibi/releases/latest", url)
    }

    @Test
    fun `Finds the file of each device in a release with the names of build_push`() {
        fun file(variant: String) = "https://github.com/lhzin0/onibi/releases/download/v1.0.1/onibi$variant-v1.0.1.apk"
        val abis = listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
        val assets = (listOf("") + abis.map { "-$it" }).joinToString { """{"name": "x", "browser_download_url": "${file(it)}"}""" }

        val release = Json { ignoreUnknownKeys = true }.decodeFromString<GithubRelease>(
            """{"tag_name": "v1.0.1", "body": "", "html_url": "https://github.com/lhzin0/onibi/releases/tag/v1.0.1",
                "prerelease": false, "draft": false, "assets": [$assets]}""",
        )

        assertTrue(isNewVersion(release.version, "1.0.0"))
        abis.forEach { assertEquals(file("-$it"), release.downloadLinkFor(it)) }
        assertEquals(file(""), release.downloadLinkFor("riscv64"))
    }

    @Test
    fun `Check new nightly version (Tachi format)`() {
        assertTrue(isNewVersion("1.2.3-r2", "1.2.3-r1")) // tachi format
        assertFalse(isNewVersion("1.2.4-r1", "1.2.3")) // Unlikely to happened, but we should try anyway
    }

    @Test
    fun `Check new nightly version (Yokai format)`() {
        assertTrue(isNewVersion("r2", "1.2.3-r1")) // yokai format
        assertFalse(isNewVersion("r1", "1.2.3")) // Unlikely to happened, but we should try anyway
    }

    @Test
    fun `Nightly shouldn't get Prod build`() {
        assertFalse(isNewVersion("1.2.3", "1.2.3-r2"))
        assertFalse(isNewVersion("1.2.4", "1.2.3-r2"))
        assertFalse(isNewVersion("1.2.4", "1.2.3-r0"))
        assertFalse(isNewVersion("1.2.4.1", "1.2.4-r2"))
    }

    @Test
    fun `Check new beta version`() {
        assertFalse(isNewVersion("1.2.3-b1", "1.2.3-b2"))
        assertFalse(isNewVersion("1.2.2-b3", "1.2.3-b2"))
        assertTrue(isNewVersion("1.2.3-b3", "1.2.3-b2"))
        assertTrue(isNewVersion("1.2.4-b1", "1.2.3-b1"))
    }

    @Test
    fun `Beta should get Prod build`() {
        assertTrue(isNewVersion("1.2.4.1", "1.2.3-b2"))
        assertTrue(isNewVersion("1.2.4", "1.2.3-b2"))
        assertTrue(isNewVersion("1.2.3", "1.2.3-b2"))
        assertTrue(isNewVersion("1.2.3", "1.2.2.1-b2"))

        assertFalse(isNewVersion("1.2.2.1", "1.2.3-b2"))
        assertFalse(isNewVersion("1.2.2", "1.2.3-b2"))
        assertFalse(isNewVersion("1.2.2", "1.2.2.1-b2"))
    }

    @Test
    fun `Prod should get latest Prod build`() {
        assertFalse(isNewVersion("1.2.1", "1.2.2"))
        assertFalse(isNewVersion("1.2.2.1", "1.2.3"))
        assertFalse(isNewVersion("1.2.3", "1.2.3.1"))
        assertFalse(isNewVersion("1.2.3.1", "1.2.3.2"))

        assertTrue(isNewVersion("1.2.4", "1.2.3"))
        assertTrue(isNewVersion("1.2.4.1", "1.2.4"))
        assertTrue(isNewVersion("1.2.4.2", "1.2.4.1"))
    }

    @Test
    fun `Prod should get latest Prod build (Check for Betas)`() {
        assertTrue(isNewVersion("1.2.4-b1", "1.2.3"))
        assertTrue(isNewVersion("1.3.0-b1", "1.2.3"))
        assertTrue(isNewVersion("2.0.0-b1", "1.2.3"))
    }

    @Test
    fun `Prod shouldn't get nightly build (Check for Betas)`() {
        assertFalse(isNewVersion("r1", "1.2.3"))
    }

    @Test
    fun `Latest version check`() {
        assertFalse(isNewVersion("1.2.3", "1.2.3"))
        assertFalse(isNewVersion("1.2.3.1", "1.2.3.1"))
        assertFalse(isNewVersion("1.2.3-r1", "1.2.3-r1"))

        assertFalse(isNewVersion("1.2.3-r1", "1.2.3-r1"))
        assertFalse(isNewVersion("r1", "1.2.4-r1"))
    }

    @Test
    fun `Only the skipped version is skipped`() {
        val skipped = mockk<Preference<String>> { every { get() } returns "1.2.3" }
        val preferences = mockk<PreferencesHelper> { every { skippedAppUpdate() } returns skipped }
        val checker = AppUpdateChecker(mockk(), mockk(), preferences)

        assertTrue(checker.isSkipped("1.2.3"))
        assertFalse(checker.isSkipped("1.2.4"))
    }

    @Test
    fun `Nothing is skipped by default`() {
        val skipped = mockk<Preference<String>> { every { get() } returns "" }
        val preferences = mockk<PreferencesHelper> { every { skippedAppUpdate() } returns skipped }
        val checker = AppUpdateChecker(mockk(), mockk(), preferences)

        assertFalse(checker.isSkipped("1.2.3"))
    }

    private fun isNewVersion(newVersion: String, currentVersion: String): Boolean {
        return appUpdateChecker.isNewVersion(newVersion, currentVersion)
    }
}
