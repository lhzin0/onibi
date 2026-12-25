package eu.kanade.tachiyomi.data.preference

import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.core.preference.PreferenceStore
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class PreferencesHelperTest {

    @Test
    fun `a backup doesn't tell another installation that it already asked to show notifications`() {
        val store = mockk<PreferenceStore>(relaxed = true)

        PreferencesHelper(mockk(), store).hasShownNotifPermission()

        verify { store.getBoolean(match { Preference.isAppState(it) }, false) }
    }
}
