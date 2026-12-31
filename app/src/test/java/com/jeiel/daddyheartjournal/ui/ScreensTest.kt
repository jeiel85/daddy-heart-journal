package com.jeiel.daddyheartjournal.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Settings
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.domain.Questions
import com.jeiel.daddyheartjournal.ui.components.LocalPhotos
import com.jeiel.daddyheartjournal.ui.screens.*
import com.jeiel.daddyheartjournal.ui.theme.JournalTheme
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.viewmodel.JournalActions
import com.jeiel.daddyheartjournal.viewmodel.Recording
import com.jeiel.daddyheartjournal.voice.Playing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy
import kotlin.math.abs
import kotlin.math.sin

/** 모든 화면을 app/build/screens에 그린다. 그리다 멈추면 시험이 깨지고, 모양은 그림으로 본다. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ScreensTest(private val shot: Shot) {
    @get:Rule val rule = createComposeRule()

    class Shot(val name: String, val device: String = PHONE, val dark: Boolean = false, val font: Float = 1f, val tab: Tab? = null, val content: @Composable () -> Unit) {
        override fun toString() = name
    }

    @Test
    fun draw() {
        RuntimeEnvironment.setQualifiers(shot.device)
        RuntimeEnvironment.setFontScale(shot.font)
        rule.setContent {
            JournalTheme(shot.dark) {
                CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink, LocalPhotos provides Samples.loader) {
                    Column(Modifier.fillMaxSize().background(LocalInk.current.paper)) {
                        Box(Modifier.weight(1f)) { shot.content() }
                        shot.tab?.let { Tabs(it, if ("empty" in shot.name) 0 else 1) {} }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/screens/${shot.name}.png")
    }

    companion object {
        private const val PHONE = "ko-rKR-w392dp-h780dp-port-notnight-420dpi"
        private const val TALL = "ko-rKR-w392dp-h1500dp-port-notnight-420dpi"
        private const val SMALL = "ko-rKR-w340dp-h680dp-port-notnight-320dpi"
        private const val TABLET = "ko-rKR-w900dp-h1280dp-port-notnight-240dpi"

        private val go = Navigator(null)
        private val actions = Proxy.newProxyInstance(JournalActions::class.java.classLoader, arrayOf(JournalActions::class.java)) { self, method, args -> if (method.name == "equals") self === args[0] else if (method.name == "hashCode") 0 else null } as JournalActions
        private val journal = Journal(Samples.data, Samples.TODAY)
        private val empty = Journal(JournalData(), Samples.TODAY)
        private val onlyPeople = Journal(JournalData(people = Samples.people), Samples.TODAY)
        private val fresh = Journal(JournalData(Samples.people, listOf(Letter(1, date = Samples.TODAY, question = Questions.groups[0].questions[0]))), Samples.TODAY)
        private val settings = Settings(lastBackupAt = Days.at("2026-12-01", "10:00"), lastChangeAt = Days.at("2026-12-30", "10:00"), weekly = 0)
        private val live = Recording(9, 42_000, List(300) { i -> abs(sin(i * .31) * 6 + sin(i * 1.3) * 3).toInt().coerceIn(0, 9) })

        private fun letters(j: Journal = journal, lock: Boolean = false, search: Boolean = false) = @Composable { LettersScreen(j, actions, go, lock, search) }
        private fun write(j: Journal = journal, id: Long = 9, recording: Recording? = null) = @Composable { WriteScreen(j, recording, null, actions, go, id, false) }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots() = listOf(
            Shot("01-letters", tab = Tab.LETTERS, content = letters()),
            Shot("02-letters-dark", dark = true, tab = Tab.LETTERS, content = letters()),
            Shot("03-letters-big-font", SMALL, font = 1.6f, tab = Tab.LETTERS, content = letters(lock = true)),
            Shot("04-letters-tablet", TABLET, tab = Tab.LETTERS, content = letters()),
            Shot("05-empty-first-run", tab = Tab.LETTERS, content = letters(empty)),
            Shot("06-empty-no-letters", tab = Tab.LETTERS, content = letters(onlyPeople)),
            Shot("07-letters-search", tab = Tab.LETTERS, content = letters(search = true)),
            Shot("10-write", TALL, content = write()),
            Shot("11-write-new", content = write(fresh, 1)),
            Shot("12-write-recording", content = write(recording = live)),
            Shot("13-write-paused-dark", dark = true, content = write(recording = live.copy(paused = true))),
            Shot("14-write-big-font", SMALL, font = 1.6f, content = write(recording = live)),
            Shot("15-write-tablet", TABLET, content = write()),
            Shot("20-read", TALL) { LetterScreen(journal, Playing(1, 31_000, 84_000, true), actions, go, 9) },
            Shot("21-read-dark", dark = true) { LetterScreen(journal, null, actions, go, 9) },
            Shot("22-read-voice-only") { LetterScreen(journal, null, actions, go, 7) },
            Shot("23-read-tablet", TABLET) { LetterScreen(journal, null, actions, go, 9) },
            Shot("24-read-big-font", SMALL, font = 1.6f) { LetterScreen(journal, null, actions, go, 6) },
            Shot("30-sealed", content = { LetterScreen(journal, null, actions, go, 3) }),
            Shot("31-sealed-arrived-dark", dark = true) { LetterScreen(journal, null, actions, go, 1) },
            Shot("32-sealed-list", tab = Tab.SEALED) { SealedScreen(journal, go) },
            Shot("33-empty-sealed", tab = Tab.SEALED) { SealedScreen(empty, go) },
            Shot("34-seal") { SealScreen(journal, actions, go, 9) },
            Shot("35-seal-change") { SealScreen(journal, actions, go, 3) },
            Shot("36-seal-big-font", SMALL, font = 1.6f) { SealScreen(journal, actions, go, 5) },
            Shot("40-questions", tab = Tab.QUESTIONS) { QuestionsScreen(journal, actions, go) },
            Shot("41-questions-dark", dark = true, tab = Tab.QUESTIONS) { QuestionsScreen(empty, actions, go) },
            Shot("50-people") { PeopleScreen(journal, go) },
            Shot("51-person") { PersonScreen(journal, actions, go, 1, 0) },
            Shot("52-person-new-big-font", SMALL, font = 1.6f) { PersonScreen(empty, actions, go, 0, 0) },
            Shot("53-book") { BookScreen(journal, go, { _, _ -> }) { _, _ -> } },
            Shot("54-more", TALL, tab = Tab.MORE) { MoreScreen(journal, settings, actions, go, {}) {} },
            Shot("55-more-big-font", SMALL, font = 1.6f, dark = true, tab = Tab.MORE) { MoreScreen(journal, Settings(), actions, go, {}) {} },
        )
    }
}
