package com.jeiel.daddyheartjournal.domain

import com.jeiel.daddyheartjournal.data.Person

/** 봉투를 열 날로 권할 때. */
data class SealChoice(val label: String, val date: String)

object Seals {
    private val AGES = listOf(1, 7, 10, 13, 16, 19, 20, 30, 40, 50, 60)

    fun choices(to: List<Person>, today: String): List<SealChoice> = buildList {
        to.filter { it.birthday.isNotEmpty() }.forEach { p ->
            Journal.nextBirthday(p, Days.plus(today, 1))?.let { add(SealChoice("${p.name} 다음 생일", it)) }
            AGES.map { age -> SealChoice("${p.name} ${age}살 생일", Days.plusMonths(p.birthday, age * 12)) }
                .filter { it.date > today && none { c -> c.date == it.date } }.take(if (to.size > 1) 2 else 4).forEach(::add)
        }
        add(SealChoice("1년 뒤", Days.plusMonths(today, 12)))
        add(SealChoice("5년 뒤", Days.plusMonths(today, 60)))
        add(SealChoice("10년 뒤", Days.plusMonths(today, 120)))
    }
}
