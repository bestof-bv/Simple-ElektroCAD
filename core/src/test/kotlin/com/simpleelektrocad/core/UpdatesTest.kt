package com.simpleelektrocad.core

import com.simpleelektrocad.core.update.Updates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdatesTest {
    @Test
    fun comparesVersions() {
        assertTrue(Updates.isNewer("1.0.0", "0.9.10"))
        assertTrue(Updates.isNewer("v0.9.10", "0.9.9-nano"))
        assertTrue(Updates.isNewer("1.0.1", "1.0"))
        assertFalse(Updates.isNewer("0.9.10", "0.9.10"))
        assertFalse(Updates.isNewer("0.9.9", "1.0.0"))
        assertFalse(Updates.isNewer("1.0.0", "dev"))
    }

    @Test
    fun picksTheAssetOfEachInstallation() {
        val r = Updates.parse(
            """{"tag_name":"v1.0.0","html_url":"https://example/rel","body":"notes","assets":[
            {"name":"SimpleElektroCAD-1.0.0.apk","browser_download_url":"a"},
            {"name":"SimpleElektroCAD-Nano-1.0.0.apk","browser_download_url":"n"},
            {"name":"SimpleElektroCAD-1.0.0.msi","browser_download_url":"m"},
            {"name":"SimpleElektroCAD-Setup-1.0.0.exe","browser_download_url":"e"},
            {"name":"SimpleElektroCAD-Handleiding-NL-1.0.0.pdf","browser_download_url":"p"}]}""",
        )
        assertEquals("1.0.0", r.version)
        assertEquals("a", r.asset(Updates.Kind.APK)?.url)
        assertEquals("n", r.asset(Updates.Kind.NANO_APK)?.url)
        assertEquals("m", r.asset(Updates.Kind.MSI)?.url)
        assertEquals("e", r.asset(Updates.Kind.SETUP_EXE)?.url)
    }
}
