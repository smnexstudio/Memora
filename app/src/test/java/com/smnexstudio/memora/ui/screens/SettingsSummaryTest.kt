package com.smnexstudio.memora.ui.screens

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsSummaryTest {
    @Test fun reminderTimeSummaryIsPlainClockAndEarly() {
        assertEquals("9:00 am, on the day and early", reminderTimeSummary(9, 0))
        assertEquals("9:30 pm, on the day and early", reminderTimeSummary(21, 30))
    }

    @Test fun festivalSummarySaysHowManyAreOn() {
        assertEquals("India, 12 on", festivalSummary("India", 12))
        assertEquals("India, US, none on", festivalSummary("India, US", 0))
    }

    @Test fun signatureSummaryUsesTrimmedSignature() {
        assertEquals("Signed “SM”", signatureSummary(" SM "))
        assertEquals("Not signed yet", signatureSummary(""))
        assertEquals("Not signed yet", signatureSummary("   "))
    }

    @Test fun lockSummaryIsOnOrOff() {
        assertEquals("On", lockSummary(true))
        assertEquals("Off", lockSummary(false))
    }

    @Test fun backupSummaryShowsLastBackupDay() {
        assertEquals("No backup yet", backupSummary(null))
        val at = LocalDate.of(2026, 10, 3).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals("Last backup 3 October", backupSummary(at))
    }

    @Test fun themeSummaryNamesTheChosenMode() {
        assertEquals("Same as the phone", themeSummary("system"))
        assertEquals("Light", themeSummary("light"))
        assertEquals("Dark", themeSummary("dark"))
    }

    @Test fun checksSummarySaysAllGoodOrHowManyNeedFixing() {
        assertEquals("All good", checksSummary(0))
        assertEquals("1 of 4 needs fixing", checksSummary(1))
        assertEquals("2 of 4 need fixing", checksSummary(2))
        assertEquals("4 of 4 need fixing", checksSummary(4))
    }

    @Test fun aboutSummaryShowsVersionAndUpdateState() {
        assertEquals("Version 2.1.0", aboutSummary("2.1.0", null, false))
        assertEquals("Version 2.1.0, up to date", aboutSummary("2.1.0", null, true))
        assertEquals("Version 2.1.0, 2.2.0 is ready", aboutSummary("2.1.0", "2.2.0", false))
        assertEquals("Version 2.1.0, 2.2.0 is ready", aboutSummary("2.1.0", "2.2.0", true))
    }
}
