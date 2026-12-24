package eu.kanade.tachiyomi.network

import android.webkit.CookieManager
import eu.kanade.tachiyomi.core.preference.PreferenceStore
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AndroidCookieJarTest {

    @AfterEach
    fun tearDown() {
        unmockkStatic(CookieManager::class)
    }

    @Test
    fun `the WebView is only loaded for the first request`() {
        mockkStatic(CookieManager::class)
        every { CookieManager.getInstance() } returns mockk {
            every { getCookie(any<String>()) } returns "one=1; two=2"
        }

        val cookieJar = AndroidCookieJar()
        verify(exactly = 0) { CookieManager.getInstance() }

        repeat(2) {
            val cookies = cookieJar.loadForRequest("https://example.org/".toHttpUrl())
            assertEquals(listOf("one" to "1", "two" to "2"), cookies.map { it.name to it.value })
        }
        verify(exactly = 1) { CookieManager.getInstance() }
    }

    @Test
    fun `the user agent is only worked out when it's asked for`() {
        var timesAsked = 0
        val store = mockk<PreferenceStore> {
            every { getBoolean(any(), any()) } returns mockk()
            every { getString(any(), any()) } answers { mockk { every { get() } returns secondArg() } }
        }

        val preferences = NetworkPreferences(store, false) { "agent".also { timesAsked++ } }
        preferences.verboseLogging()
        assertEquals(0, timesAsked)

        repeat(2) { assertEquals("agent", preferences.defaultUserAgent().get()) }
        assertEquals(1, timesAsked)
    }
}
