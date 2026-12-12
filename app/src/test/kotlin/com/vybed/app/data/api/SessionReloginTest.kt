package com.vybed.app.data.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionReloginTest {
    @Test
    fun oldSessionBodyDetected() {
        assertTrue(
            SessionRelogin.isReloginBody(
                """{"ok":false,"error":"session_relogin_required","relogin_required":true}""",
            ),
        )
        assertFalse(
            SessionRelogin.isReloginBody("""{"ok":false,"error":"unauthorized"}"""),
        )
    }
}
