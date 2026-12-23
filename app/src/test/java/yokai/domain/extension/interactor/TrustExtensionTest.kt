package yokai.domain.extension.interactor

import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.extension.model.Extension
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import yokai.domain.source.SourcePreferences

class TrustExtensionTest {

    private var trusted = setOf("a.b:1:old", "a.bc:3:kept")
    private val preference = mockk<Preference<Set<String>>> {
        every { get() } answers { trusted }
        every { set(any()) } answers { trusted = firstArg() }
    }
    private val sourcePreferences = mockk<SourcePreferences> {
        every { trustedExtensions() } returns preference
    }

    private fun extension(pkgName: String, versionCode: Long) =
        Extension.Untrusted(pkgName, pkgName, "1", versionCode, 1.6, "new")

    @Test
    fun `trusting several replaces their old keys and keeps the others`() {
        TrustExtension(mockk(), sourcePreferences).trust(listOf(extension("a.b", 2), extension("c.d", 5)))

        assertEquals(setOf("a.bc:3:kept", "a.b:2:new", "c.d:5:new"), trusted)
    }
}
