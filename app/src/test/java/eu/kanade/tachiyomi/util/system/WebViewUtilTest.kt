package eu.kanade.tachiyomi.util.system

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WebViewUtilTest {

    // As Chrome 158 and WebView 157 send them
    @Test
    fun `brands follow the claimed version`() {
        assertEquals(
            listOf(
                Triple("Chromium", "158", "158.0.8127.42"),
                Triple("Not.A/Brand", "24", "24.0.0.0"),
                Triple("Google Chrome", "158", "158.0.8127.42"),
            ),
            chromeBrandVersions(158, "158.0.8127.42"),
        )
        assertEquals(
            listOf("Not-A.Brand", "Google Chrome", "Chromium"),
            chromeBrandVersions(157, "157.0.8103.50").map { it.first },
        )
    }

    @Test
    fun `only the code of Chromium that reads the package name is recognized`() {
        fun trace(className: String, methodName: String) =
            arrayOf(
                StackTraceElement("java.lang.Thread", "getStackTrace", null, 0),
                StackTraceElement(className, methodName, null, 0),
            )
        assertTrue(isChromiumCall(trace("org.chromium.base.BuildInfo", "getAll")))
        assertTrue(isChromiumCall(trace("org.chromium.base.ApkInfo", "<init>")))
        assertTrue(isChromiumCall(trace("org.chromium.base.buildinfo", "GETPACKAGENAME")))
        assertFalse(isChromiumCall(trace("org.chromium.base.BuildInfo", "toString")))
        assertFalse(isChromiumCall(trace("android.app.Activity", "getPackageName")))
        assertFalse(isChromiumCall(emptyArray()))
    }
}
