package com.jeiel.daddyheartjournal.ui.screens

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination

enum class Tab(val route: String, val label: String) { LETTERS("letters", "기록"), QUESTIONS("questions", "질문"), SEALED("sealed", "봉한 편지"), MORE("more", "더보기") }

/** 화면 이동. 그림만 그리는 시험에서는 [nav]가 없다. */
class Navigator(private val nav: NavController?) {
    fun back() { nav?.popBackStack() }

    fun tab(tab: Tab) {
        nav?.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun write(id: Long, record: Boolean = false) = to("write/$id?record=$record")
    fun letter(id: Long) = to("letter/$id")
    fun seal(id: Long) = to("seal/$id")

    /** 봉하고 나면 쓰던 화면과 읽던 화면을 건너뛰고 탭으로 돌아간다. */
    fun home() { while (nav != null && nav.currentDestination?.route !in Tab.entries.map { it.route } && nav.popBackStack()) Unit }
    fun people() = to("people")
    /** [letterId]가 있으면 그 글의 받는 사람으로 더한다. */
    fun person(id: Long = 0, letterId: Long = 0) = to("person/$id?letter=$letterId")
    fun book() = to("book")

    private fun to(route: String) { nav?.navigate(route) { launchSingleTop = true } }
}
