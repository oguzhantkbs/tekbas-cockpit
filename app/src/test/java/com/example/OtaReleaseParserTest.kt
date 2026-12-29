package com.example

import com.example.features.OtaUpdateAndDiagnosticsManager
import org.junit.Assert.assertEquals
import org.junit.Test

class OtaReleaseParserTest {
    @Test
    fun `normalizes github repo shorthand`() {
        assertEquals(
            "https://api.github.com/repos/tekbas/cockpit-pro/releases/latest",
            OtaUpdateAndDiagnosticsManager.normalizeSourceToEndpoint("tekbas/cockpit-pro")
        )
        assertEquals(
            "https://api.github.com/repos/oguzhantkbs/tekbas-cockpit/releases/latest",
            OtaUpdateAndDiagnosticsManager.normalizeSourceToEndpoint("https://github.com/oguzhantkbs/tekbas-cockpit")
        )
    }
}