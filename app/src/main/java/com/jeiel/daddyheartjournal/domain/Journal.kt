package com.jeiel.daddyheartjournal.domain

import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.Picture
import com.jeiel.daddyheartjournal.data.Voice

/** 글 하나와 거기 딸린 것. */
data class Entry(val letter: Letter, val to: List<Person>, val voices: List<Voice>, val pictures: List<Picture>) {
    val id: Long get() = letter.id
    val names: String get() = to.joinToString(", ") { it.name }
    val voiceMillis: Long get() = voices.sumOf { it.millis }

    /** 목록에 보일 한 줄. 제목이 없으면 글의 첫 줄, 글도 없으면 무엇이 들었는지. */
    val headline: String
        get() = letter.title.trim().ifEmpty { letter.body.trim().lineSequence().first().trim() }
            .ifEmpty { letter.question }.ifEmpty { if (voices.isNotEmpty()) "목소리" else if (pictures.isNotEmpty()) "사진" else "빈 글" }

    /** [headline] 아래에 보일 나머지. */
    val snippet: String
        get() = letter.body.trim().let { body -> if (letter.title.isBlank()) body.substringAfter('\n', "") else body }.replace(Regex("""\s+"""), " ").trim()
}

data class Birthday(val person: Person, val date: String, val days: Int, val turning: Int)

/** 기록에서 화면에 보일 것을 셈한다. */
class Journal(val data: JournalData, val today: String) {
    val people: List<Person> = data.people

    /** 아무것도 적지 않은 글까지 모두. 쓰는 화면만 쓴다. */
    private val all: Map<Long, Entry> = run {
        val people = data.people.associateBy { it.id }
        val to = data.addresses.groupBy({ it.letterId }, { people.getValue(it.personId) })
        val voices = data.voices.groupBy { it.letterId }
        val pictures = data.pictures.groupBy { it.letterId }
        data.letters.associate { it.id to Entry(it, to[it.id].orEmpty(), voices[it.id].orEmpty(), pictures[it.id].orEmpty()) }
    }

    val entries: List<Entry> = data.letters.map { all.getValue(it.id) }.filterNot { data.isBlank(it.letter) }

    /** 읽을 수 있는 글. 봉한 편지는 빠진다. */
    val open: List<Entry> = entries.filterNot { it.letter.isSealed }
    val sealed: List<Entry> = entries.filter { it.letter.isSealed }.sortedBy { it.letter.sealedUntil }
    val arrived: List<Entry> = sealed.filter { it.letter.sealedUntil <= today }
    val waiting: List<Entry> = sealed.filter { it.letter.sealedUntil > today }

    fun entry(id: Long): Entry? = all[id]
    fun person(id: Long): Person? = people.firstOrNull { it.id == id }

    /** 봉한 편지의 내용은 찾기에도 나오지 않는다. */
    fun find(query: String, personId: Long): List<Entry> {
        val words = query.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        return open.filter { e ->
            (personId == 0L || e.to.any { it.id == personId }) &&
                words.all { w -> listOf(e.letter.title, e.letter.body, e.letter.tags, e.letter.question, e.names).any { it.contains(w, ignoreCase = true) } }
        }
    }

    /** 지난 해들의 오늘 쓴 글. */
    val onThisDay: List<Entry> = open.filter { it.letter.date < today && it.letter.date.drop(5) == today.drop(5) }

    /** 이 질문을 보고 쓴 글. */
    fun answer(question: String): Entry? = entries.firstOrNull { it.letter.question == question }

    /** 다가오는 생일. 가까운 것부터. */
    fun birthdays(within: Int): List<Birthday> = people.mapNotNull { p ->
        val date = nextBirthday(p, today) ?: return@mapNotNull null
        Birthday(p, date, Days.between(today, date), date.take(4).toInt() - p.birthday.take(4).toInt()).takeIf { it.days <= within }
    }.sortedBy { it.days }

    companion object {
        /** [from] 당일을 포함해 다음에 오는 생일. 태어난 날 자체는 생일로 세지 않는다. */
        fun nextBirthday(person: Person, from: String): String? {
            if (person.birthday.isEmpty()) return null
            val years = (from.take(4).toInt() - person.birthday.take(4).toInt()).coerceAtLeast(1)
            return listOf(years, years + 1).map { Days.plusMonths(person.birthday, it * 12) }.first { it >= from }
        }

        /** 그날의 나이. "5살 3개월", "8개월", "태어난 지 12일", "태어나기 40일 전". 생일을 모르면 비어 있다. */
        fun age(person: Person, date: String): String {
            val birth = person.birthday
            if (birth.isEmpty()) return ""
            if (date < birth) return "태어나기 ${Days.between(date, birth)}일 전"
            var months = 0
            while (Days.plusMonths(birth, months + 12) <= date) months += 12
            while (Days.plusMonths(birth, months + 1) <= date) months++
            return when {
                months == 0 -> Days.between(birth, date).let { if (it == 0) "태어난 날" else "태어난 지 ${it}일" }
                months < 12 -> "${months}개월"
                // 어른에게는 몇 개월인지가 뜻이 없다.
                months >= 19 * 12 || months % 12 == 0 -> "${months / 12}살"
                else -> "${months / 12}살 ${months % 12}개월"
            }
        }

        fun length(millis: Long): String = ((millis + 500) / 1000).let { s -> if (s >= 3600) "${s / 3600}:${two(s / 60 % 60)}:${two(s % 60)}" else "${s / 60}:${two(s % 60)}" }
        private fun two(n: Long) = n.toString().padStart(2, '0')
    }
}
