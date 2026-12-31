package com.jeiel.daddyheartjournal.domain

import com.jeiel.daddyheartjournal.data.Address
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.Voice
import com.jeiel.daddyheartjournal.voice.VoiceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalTest {
    private val kid = Person(1, "민준", birthday = "2021-09-12")

    @Test
    fun ageOnTheDayItWasWritten() {
        fun age(date: String, birth: String = kid.birthday) = Journal.age(kid.copy(birthday = birth), date)
        assertEquals("태어나기 12일 전", age("2021-08-31"))
        assertEquals("태어난 날", age("2021-09-12"))
        assertEquals("태어난 지 29일", age("2021-10-11"))
        assertEquals("1개월", age("2021-10-12"))
        assertEquals("11개월", age("2022-09-11"))
        assertEquals("1살", age("2022-09-12"))
        assertEquals("5살 3개월", age("2026-12-31"))
        assertEquals("38살", age("2026-12-31", "1988-05-03"))
        assertEquals("1살", age("2025-02-28", "2024-02-29"))
        assertEquals("", age("2026-12-31", ""))
    }

    @Test
    fun nextBirthdayIncludesTodayAndSurvivesLeapDays() {
        assertEquals("2026-09-12", Journal.nextBirthday(kid, "2026-09-12"))
        assertEquals("2027-09-12", Journal.nextBirthday(kid, "2026-09-13"))
        assertEquals("2027-02-28", Journal.nextBirthday(kid.copy(birthday = "2024-02-29"), "2026-12-31"))
        assertEquals("2028-02-29", Journal.nextBirthday(kid.copy(birthday = "2024-02-29"), "2027-03-01"))
        // 아직 태어나지 않은 아이는 첫돌이 다음 생일이다.
        assertEquals("2028-03-01", Journal.nextBirthday(kid.copy(birthday = "2027-03-01"), "2026-12-31"))
        assertNull(Journal.nextBirthday(kid.copy(birthday = ""), "2026-12-31"))
    }

    @Test
    fun sealedLettersStayOutOfListsAndSearchUntilOpened() {
        val letters = listOf(
            Letter(1, body = "바다에 갔다", date = "2026-01-01", sealedUntil = "2027-01-01"), Letter(2, body = "바다 사진", date = "2026-01-02"),
            Letter(3, body = "바다 편지", date = "2025-12-31", sealedUntil = "2026-12-31"), Letter(4, body = "연 바다", date = "2024-12-31", sealedUntil = "2025-01-01", openedOn = "2025-01-02"),
            Letter(5, date = "2026-12-31"),
        )
        val j = Journal(JournalData(listOf(kid), letters, listOf(Address(2, 1))), "2026-12-31")
        assertEquals(listOf(2L, 4L), j.find("바다", 0).map { it.id })
        assertEquals(listOf(2L), j.find("바다 민준", 1).map { it.id })
        assertEquals(listOf(3L), j.arrived.map { it.id })
        assertEquals(listOf(1L), j.waiting.map { it.id })
        assertEquals(listOf(4L), j.onThisDay.map { it.id })
        // 아직 아무것도 적지 않은 글은 목록에는 없고, 쓰는 화면에서는 찾을 수 있다.
        assertTrue(j.entries.none { it.id == 5L } && j.entry(5) != null)
    }

    @Test
    fun headlineFallsBackToWhatTheLetterHolds() {
        fun entry(l: Letter, voices: List<Voice> = emptyList()) = Entry(l, emptyList(), voices, emptyList())
        assertEquals("제목" to "첫 줄 둘째 줄", entry(Letter(title = "제목", body = "첫 줄\n둘째 줄", date = "")).let { it.headline to it.snippet })
        assertEquals("첫 줄" to "둘째 줄", entry(Letter(body = "\n첫 줄\n\n둘째 줄", date = "")).let { it.headline to it.snippet })
        assertEquals("질문?", entry(Letter(question = "질문?", date = "")).headline)
        assertEquals("목소리", entry(Letter(date = ""), listOf(Voice(1, 1, "a.m4a", 1000))).headline)
    }

    @Test
    fun sealChoicesAreAllInTheFutureAndNotRepeated() {
        val choices = Seals.choices(listOf(kid), "2026-12-31")
        assertEquals("민준 다음 생일" to "2027-09-12", choices.first().let { it.label to it.date })
        assertTrue("민준 7살 생일" to "2028-09-12" in choices.map { it.label to it.date })
        assertTrue(choices.all { it.date > "2026-12-31" })
        assertEquals(choices.size, choices.map { it.date }.toSet().size)
        assertEquals(listOf("1년 뒤", "5년 뒤", "10년 뒤"), Seals.choices(emptyList(), "2026-12-31").map { it.label })
        // 오늘이 생일이면 다음 생일은 내년이다.
        assertEquals("2027-09-12", Seals.choices(listOf(kid), "2026-09-12").first().date)
    }

    @Test
    fun datesTypedForTheFutureAreReadAsTheFuture() {
        fun ahead(text: String) = DateInput.parseAhead(text, "2026-12-31")
        assertEquals("2033-12-28", ahead("331228"))
        assertEquals("2027-03-01", ahead("3월 1일"))
        assertEquals("2028-09-12", ahead("2028.9.12"))
        assertEquals("2026-12-30", ahead("2026.12.30"))
        assertNull(ahead("33-13-01"))
    }

    @Test
    fun voiceLevelsAreSqueezedKeepingThePeaks() {
        assertEquals("", VoiceFiles.squeeze(emptyList()))
        assertEquals("19", VoiceFiles.squeeze(listOf(1, 9)))
        val long = VoiceFiles.squeeze(List(1000) { if (it == 500) 9 else 1 })
        assertEquals(VoiceFiles.BARS, long.length)
        assertEquals(1, long.count { it == '9' })
        assertEquals(listOf(0, 0, 9), listOf(0, 100, 32767).map(VoiceFiles::level))
    }

    @Test
    fun questionsAreAllDifferent() {
        val all = Questions.groups.flatMap { it.questions }
        assertEquals(all.size, all.toSet().size)
    }
}
