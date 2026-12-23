package eu.kanade.tachiyomi.data.track

import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.core.preference.PreferenceStore
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrackPreferencesTest {

    private var stored = -1L
    private val pending = mockk<Preference<Long>> {
        every { get() } answers { stored }
        every { set(any()) } answers { stored = firstArg() }
        every { delete() } answers { stored = -1L }
    }
    private val store = mockk<PreferenceStore> { every { getLong(any(), -1L) } returns pending }
    private val preferences = TrackPreferences(store)
    private val anilist = service(2L)
    private val bangumi = service(5L)

    private fun service(id: Long) = mockk<TrackService> { every { this@mockk.id } returns id }

    @Test
    fun `a login result nobody asked for is refused`() {
        assertFalse(preferences.finishLogin(anilist))
    }

    @Test
    fun `a login result is taken once`() {
        preferences.startLogin(anilist)
        assertTrue(preferences.finishLogin(anilist))
        assertFalse(preferences.finishLogin(anilist))
    }

    @Test
    fun `the result of another service doesn't use up the login`() {
        preferences.startLogin(anilist)
        assertFalse(preferences.finishLogin(bangumi))
        assertTrue(preferences.finishLogin(anilist))
    }
}
