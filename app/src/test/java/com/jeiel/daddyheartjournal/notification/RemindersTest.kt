package com.jeiel.daddyheartjournal.notification

import com.jeiel.daddyheartjournal.data.Address
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.Settings
import com.jeiel.daddyheartjournal.domain.Days
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val kid = Person(4, "민준", birthday = "2021-09-12")
    private val sealed = Letter(7, "비밀 제목", "비밀", "2026-01-01", sealedUntil = "2027-03-01")
    private val data = JournalData(listOf(kid), listOf(sealed), listOf(Address(7, 4)))
    private val now = Days.at("2026-12-31", "12:00")

    @Test
    fun plansTheSealTheBirthdayAndTheWeek() {
        assertEquals(
            mapOf(Reminders.openCode(7) to Days.at("2027-03-01", "09:00"), Reminders.birthdayCode(4) to Days.at("2027-09-05", "20:30"), Reminders.WEEKLY to Days.at("2027-01-03", "20:30")),
            Reminders.plan(data, Settings(weekly = 0), now),
        )
        assertEquals(setOf(Reminders.openCode(7)), Reminders.plan(data, Settings(birthdayRemind = false), now).keys)
    }

    @Test
    fun birthdayInsideTheWeekMovesToNextYearAndTonightCounts() {
        val soon = data.copy(people = listOf(kid.copy(birthday = "2021-01-03")))
        assertEquals(Days.at("2027-12-27", "20:30"), Reminders.plan(soon, Settings(), now)[Reminders.birthdayCode(4)])
        // 2026-12-31은 목요일이다. 아직 저녁 전이면 오늘, 지났으면 다음 주.
        assertEquals(Days.at("2026-12-31", "20:30"), Reminders.plan(data, Settings(weekly = 4), now)[Reminders.WEEKLY])
        assertEquals(Days.at("2027-01-07", "20:30"), Reminders.plan(data, Settings(weekly = 4), Days.at("2026-12-31", "20:30"))[Reminders.WEEKLY])
    }

    @Test
    fun openedOrUnsealedLettersDoNotRing() {
        listOf(sealed.copy(openedOn = "2027-01-01"), sealed.copy(sealedUntil = "")).forEach {
            assertNull(Reminders.plan(data.copy(letters = listOf(it)), Settings(), now)[Reminders.openCode(7)])
            assertNull(Reminders.text(Reminders.openCode(7), data.copy(letters = listOf(it)), Settings(), "2027-03-01"))
        }
    }

    @Test
    fun textNeverShowsWhatIsInside() {
        val text = Reminders.text(Reminders.openCode(7), data, Settings(), "2027-03-01")!!
        assertEquals("민준에게 쓴 편지예요", text.body)
        assertFalse("비밀" in text.title + text.body)
        assertEquals("민준 생일이 7일 남았어요", Reminders.text(Reminders.birthdayCode(4), data, Settings(), "2027-09-05")!!.title)
        assertNull(Reminders.text(Reminders.birthdayCode(4), data, Settings(birthdayRemind = false), "2027-09-05"))
        assertNull(Reminders.text(Reminders.WEEKLY, data, Settings(), "2027-01-03"))
    }

    @Test
    fun permissionIsAskedOnlyWhenThereIsSomethingToSay() {
        assertFalse(Reminders.needed(JournalData(letters = listOf(Letter(1, "글", date = "2026-01-01")), people = listOf(Person(1, "여보"))), Settings()))
        assertTrue(Reminders.needed(JournalData(people = listOf(kid)), Settings()))
        assertTrue(Reminders.needed(JournalData(letters = listOf(sealed)), Settings()))
    }
}
