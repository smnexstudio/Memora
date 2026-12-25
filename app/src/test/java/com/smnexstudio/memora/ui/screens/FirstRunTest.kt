package com.smnexstudio.memora.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstRunTest {
    @Test fun asksOnFreshInstall() {
        assertTrue(asksForSignature(asked = false, signature = "", hasEvents = false))
    }

    @Test fun doesNotAskWhenAlreadyAsked() {
        assertFalse(asksForSignature(asked = true, signature = "", hasEvents = false))
    }

    @Test fun doesNotAskWhenSigned() {
        assertFalse(asksForSignature(asked = false, signature = "SM", hasEvents = false))
    }

    @Test fun doesNotAskWhenThereAreEvents() {
        assertFalse(asksForSignature(asked = false, signature = "", hasEvents = true))
    }
}
