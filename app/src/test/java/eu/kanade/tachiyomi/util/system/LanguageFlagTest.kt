package eu.kanade.tachiyomi.util.system

import android.content.Context
import android.content.res.Resources
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LanguageFlagTest {

    private val resources = mockk<Resources> {
        every { getIdentifier(any(), "drawable", "app") } returns 0
        every { getIdentifier("ic_flag_pt_BR", "drawable", "app") } returns 1
        every { getIdentifier("ic_flag_es", "drawable", "app") } returns 2
    }
    private val context = mockk<Context> {
        every { resources } returns this@LanguageFlagTest.resources
        every { packageName } returns "app"
    }

    @Test
    fun `a region has its own flag, or the one of the language`() {
        assertEquals(1, context.flagOf("pt-BR"))
        assertEquals(2, context.flagOf("es-419"))
        assertEquals(2, context.flagOf("es"))
    }

    @Test
    fun `the system is only asked once, also about what has no flag`() {
        repeat(2) { assertNull(context.flagOf("xx")) }

        verify(exactly = 1) { resources.getIdentifier("ic_flag_xx", "drawable", "app") }
    }
}
