package com.smnexstudio.memora.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

/** The plain lines on Reminder checks and Updates, worked out without the screen around them. */
class UpkeepLinesTest {
    @Test fun checkSummaryForEachFailingCount() {
        assertEquals("All good. I’ll be on time.", checkSummary(0))
        assertEquals("One thing could hold me up. Fix it and I’ll be on time.", checkSummary(1))
        assertEquals("Two things could hold me up. Fix them and I’ll be on time.", checkSummary(2))
        assertEquals("Three things could hold me up. Fix them and I’ll be on time.", checkSummary(3))
        assertEquals("Four things could hold me up. Fix them and I’ll be on time.", checkSummary(4))
    }

    @Test fun updateLineGivesInstalledDateAndSize() {
        assertEquals("You have 2.1. Released 7 October, 9.4 MB.", updateLine("2.1", "7 October", "9.4 MB"))
        assertEquals("You have 2.1. Released 7 October 2025, 9.4 MB.", updateLine("2.1", "7 October 2025", "9.4 MB"))
    }

    @Test fun updateLineLeavesOutAnUnknownDate() {
        assertEquals("You have 2.1. 9.4 MB.", updateLine("2.1", null, "9.4 MB"))
    }
}
