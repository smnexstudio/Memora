package com.smnexstudio.memora.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.smnexstudio.memora.reminders.AlertStyle
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The database, backups (export, restore, what restore refuses), typed settings and erasing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoTest {
    @Before fun freshDatabase() {
        Repo.resetForTests(ApplicationProvider.getApplicationContext())
        Repo.eraseAll()
    }

    private fun event(name: String, month: Int = 11, day: Int = 6) = MemoraEvent(
        id = 0, type = EventType.BIRTHDAY, name = name, title = null, month = month, day = day, year = 1996,
        phone = "+91 98450 12345", email = null, message = "Happy birthday {name}", offsets = listOf(3, 1),
        notes = null, contactId = "c1", lastSentYear = null,
    )

    private fun backup(events: JSONArray, settings: JSONArray = JSONArray()) =
        JSONObject().put("app", "memora").put("version", 1).put("events", events).put("settings", settings).toString()

    private fun setting(key: String, value: String) = JSONObject().put("key", key).put("value", value)

    @Test fun savesAndReadsFromMemory() {
        val id = Repo.saveEvent(event("Ananya Rao"))
        assertEquals("Ananya Rao", Repo.getEvent(id)?.name)
        assertEquals(1, Repo.events.value.size)
        assertEquals(setOf("c1"), Repo.importedContactIds())
    }

    @Test fun deletingAnEventDeletesItsHistoryAndNotes() {
        val id = Repo.saveEvent(event("Ananya Rao"))
        Repo.markSent(id, 2026, "whatsapp", "hi")
        Repo.addNote(id, NoteKind.IDEA, "Books", null)
        Repo.deleteEvent(id)
        assertNull(Repo.getEvent(id))
        assertTrue(Repo.listHistory(id).isEmpty())
        assertTrue(Repo.listNotes(id).isEmpty())
    }

    @Test fun undoingAWishPutsBackWhatWasThere() {
        val id = Repo.saveEvent(event("Ananya Rao"))
        Repo.markSent(id, 2025, "email", "last year")
        val event = Repo.getEvent(id)
        val history = Repo.listHistory(id)

        val mark = Repo.markSent(id, 2026, "whatsapp", "hi")
        assertEquals(2026, Repo.getEvent(id)?.lastSentYear)
        assertTrue(Repo.undoSent(mark))
        assertEquals(event, Repo.getEvent(id))
        assertEquals(history, Repo.listHistory(id))

        // A second tap changes nothing.
        assertFalse(Repo.undoSent(mark))
        assertEquals(event, Repo.getEvent(id))
        assertEquals(history, Repo.listHistory(id))
    }

    @Test fun undoingTheFirstWishLeavesNoSentYear() {
        val id = Repo.saveEvent(event("Ananya Rao"))
        assertTrue(Repo.undoSent(Repo.markSent(id, 2026, "sms", "hi")))
        assertNull(Repo.getEvent(id)?.lastSentYear)
        assertTrue(Repo.listHistory(id).isEmpty())
    }

    @Test fun undoKeepsAnotherWishForTheSameYear() {
        val id = Repo.saveEvent(event("Ananya Rao"))
        val first = Repo.markSent(id, 2026, "sms", "one")
        Repo.markSent(id, 2026, "email", "two")
        assertTrue(Repo.undoSent(first))
        assertEquals(2026, Repo.getEvent(id)?.lastSentYear)
        assertEquals(listOf("two"), Repo.listHistory(id).map { it.message })
    }

    @Test fun undoingALateWishLeavesALaterYearAlone() {
        val id = Repo.saveEvent(event("Ananya Rao"))
        Repo.markSent(id, 2027, "sms", "early")
        assertTrue(Repo.undoSent(Repo.markSent(id, 2026, "sms", "late")))
        assertEquals(2027, Repo.getEvent(id)?.lastSentYear)
    }

    @Test fun refusesFilesThatArentMemoraBackups() {
        assertThrows(IllegalArgumentException::class.java) { Repo.importJson("not json") }
        assertThrows(IllegalArgumentException::class.java) { Repo.importJson("""{"app":"other","events":[]}""") }
    }

    @Test fun restoreSkipsBrokenEvents() {
        val good = JSONObject().put("id", 1).put("type", "birthday").put("name", "Dev").put("message", "").put("month", 11).put("day", 6)
        val badMonth = JSONObject(good.toString()).put("id", 2).put("month", 13)
        val noName = JSONObject(good.toString()).put("id", 3).put("name", "")
        val badType = JSONObject(good.toString()).put("id", 4).put("type", "wedding-of-the-year")
        assertEquals(1, Repo.importJson(backup(JSONArray().put(good).put(badMonth).put(noName).put(badType))))
        assertEquals(listOf("Dev"), Repo.events.value.map { it.name })
    }

    @Test fun restoreTakesOnlyAllowedSettingsWithValidValues() {
        val settings = JSONArray()
            .put(setting("reminderHour", "7"))
            .put(setting("reminderMinute", "75"))      // out of range
            .put(setting("themeStyle", "board"))     // a setting older versions had
            .put(setting("appLock", "1"))              // stays on the phone it was set on
            .put(setting("appPinHash", "AAAA"))      // the PIN older versions had
            .put(setting("linkToken", "attacker"))
        Repo.importJson(backup(JSONArray(), settings))
        assertEquals(7, Prefs.reminderHour.get())
        assertEquals(0, Prefs.reminderMinute.get())
        assertFalse("themeStyle" in Repo.exportJson())
        assertFalse(Prefs.appLock.get())
        assertFalse("appPinHash" in Repo.settings.value)
        assertEquals("", Prefs.linkToken.get())
    }

    @Test fun exportLeavesOutWhatStaysOnThePhone() {
        Prefs.appLock.set(true)
        Prefs.linkToken.set("secret")
        Prefs.updateLatest.set("{}")
        Prefs.reminderHour.set(8)
        val keys = JSONObject(Repo.exportJson()).getJSONArray("settings").let { a -> List(a.length()) { a.getJSONObject(it).getString("key") } }
        assertTrue("reminderHour" in keys)
        assertFalse("appLock" in keys)
        assertFalse("linkToken" in keys)
        assertFalse("updateLatest" in keys)
    }

    @Test fun exportThenRestoreKeepsEverything() {
        val id = Repo.saveEvent(event("Ananya Rao").copy(alert = AlertStyle.ALARM, remindAt = 7 * 60 + 30))
        Repo.markSent(id, 2025, "sms", "Happy birthday")
        Repo.addNote(id, NoteKind.IDEA, "Books", null)
        val json = Repo.exportJson()
        Repo.eraseAll()
        assertEquals(1, Repo.importJson(json))
        val e = Repo.events.value.single()
        assertEquals("Ananya Rao", e.name)
        assertEquals(AlertStyle.ALARM, e.alert)
        assertEquals(450, e.remindAt)
        assertNull(e.contactId) // contact ids differ between phones
        assertEquals(1, Repo.listHistory(e.id).size)
        assertEquals("Books", Repo.listNotes(e.id).single().text)
    }

    @Test fun anOlderBackupOrABadChoiceFollowsSettings() {
        val old = JSONObject().put("id", 1).put("type", "birthday").put("name", "Dev").put("month", 11).put("day", 6).put("message", "Hi")
        val bad = JSONObject(old.toString()).put("id", 2).put("remind_how", "foghorn").put("remind_at", 5000)
        assertEquals(2, Repo.importJson(backup(JSONArray().put(old).put(bad))))
        Repo.events.value.forEach {
            assertNull(it.alert)
            assertNull(it.remindAt)
        }
    }

    @Test fun aHarmfulBackupIsCleanedOrRefused() {
        val ok = JSONObject().put("id", 1).put("type", "birthday").put("name", "Dev").put("month", 11).put("day", 6).put("message", "Hi")
        fun with(id: Any, offsets: String? = null) = JSONObject(ok.toString()).put("id", id).put("offsets", offsets)
        val list = JSONArray().put(ok).put(with(-1)).put(with(0)).put(with("x")).put(with(1))
            .put(with(2, "[400,-3,7,7]")).put(with(3, "[" + "1,".repeat(5000) + "1]")).put(with(4, "[2,1]"))
        assertEquals(4, Repo.importJson(backup(list)))
        assertEquals(mapOf(1L to listOf(3, 1), 2L to listOf(7), 3L to listOf(3, 1), 4L to listOf(2, 1)), Repo.events.value.associate { it.id to it.offsets })

        val huge = JSONObject(ok.toString()).put("message", "a".repeat(200_000))
        val deep = "{\"app\":\"memora\",\"events\":" + "[".repeat(1_000_000)
        assertThrows(IllegalArgumentException::class.java) { Repo.importJson(backup(JSONArray().put(huge))) }
        assertFalse(BackupCrypto.isEncrypted(deep))
        assertThrows(IllegalArgumentException::class.java) { Repo.importJson(deep) }
        assertEquals(4, Repo.events.value.size) // refused before anything was replaced
    }

    @Test fun upgradingKeepsPeopleAndDropsTheOldPin() {
        Repo.saveEvent(event("Ananya Rao"))
        Repo.writeSetting("appLock", "1")
        Repo.writeSetting("appPinHash", "old")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("memora.db").path
        SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("CREATE TABLE old AS SELECT * FROM events")
            it.execSQL("DROP TABLE events")
            val cols = "id, type, name, title, month, day, year, phone, email, message, offsets, notes, contact_id, last_sent_year, lunar, send_via"
            it.execSQL("CREATE TABLE events AS SELECT $cols FROM old")
            it.execSQL("DROP TABLE old")
            it.version = 5
        }
        Repo.resetForTests(context)
        assertEquals("Ananya Rao", Repo.events.value.single().name)
        assertNull(Repo.events.value.single().alert)
        assertTrue(Prefs.appLock.get())
        assertFalse("appPinHash" in Repo.settings.value)
    }

    @Test fun eraseAllLeavesNothing() {
        val id = Repo.saveEvent(event("Ananya Rao"))
        Repo.addNote(id, NoteKind.IDEA, "Books", null)
        Prefs.signature.set("SM")
        Repo.eraseAll()
        assertTrue(Repo.events.value.isEmpty())
        assertTrue(Repo.settings.value.isEmpty())
        assertTrue(Repo.allNotes().isEmpty())
    }

    @Test fun typedSettingsFallBackToTheirDefault() {
        Repo.writeSetting("reminderHour", "99")
        Repo.writeSetting("alertStyle", "foghorn")
        Repo.writeSetting("festivals", "not json")
        assertEquals(9, Prefs.reminderHour.get())
        assertEquals(com.smnexstudio.memora.reminders.AlertStyle.NOTIFICATION, Prefs.alertStyle.get())
        assertEquals(emptyList<String>(), Prefs.festivals.get())
        Prefs.defaultOffsets.set(listOf(7, 1))
        assertEquals(listOf(7, 1), Prefs.defaultOffsets.get())
    }

    @Test fun oldFestivalIdsAreRenamed() {
        Repo.writeSetting("festivals", """["diwali","new-years-day"]""")
        assertEquals(listOf("diwali-deepavali", "new-years-day"), Prefs.festivals.get())
    }
}
