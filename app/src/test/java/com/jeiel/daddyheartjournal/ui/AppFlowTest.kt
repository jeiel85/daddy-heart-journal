package com.jeiel.daddyheartjournal.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import com.jeiel.daddyheartjournal.JournalApp
import com.jeiel.daddyheartjournal.MainActivity
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.Picture
import com.jeiel.daddyheartjournal.data.Settings
import com.jeiel.daddyheartjournal.data.Voice
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Questions
import com.jeiel.daddyheartjournal.viewmodel.JournalViewModel
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 진짜 앱을 띄워 사람이 하는 순서대로 누르고, 저장된 기록으로 확인한다. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-rKR-w392dp-h820dp-port-notnight-420dpi")
class AppFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app: JournalApp = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<out ComponentActivity>? = null
    private val today = Days.today()

    private fun data(): JournalData = runBlocking { app.repository.snapshot() }
    private fun shown() = rule.onAllNodes(isRoot()).fetchSemanticsNodes().flatMap { root -> generateSequence(listOf(root)) { level -> level.flatMap { it.children }.takeIf { it.isNotEmpty() } }.flatten() }
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString(" | ")
    private fun wait(what: String, check: () -> Boolean) = try {
        // 화면의 일은 메인 루퍼에서 이어지므로, 기록만 들여다볼 때도 루퍼를 돌려 준다.
        rule.waitUntil(10_000) { rule.waitForIdle(); check() }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("$what 기다리다 멈춤. 화면: ${shown()}", e)
    }
    private fun waitFor(text: String) = wait("'$text'") { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitGone(text: String) = wait("'$text' 사라지기를") { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty() }
    private fun waitUntil(check: (JournalData) -> Boolean) = wait("기록이 바뀌기를") { check(data()) }
    private fun tap(text: String) = rule.onAllNodesWithText(text).onFirst().performClick()
    private fun tapIcon(name: String) = rule.onAllNodesWithContentDescription(name).onFirst().performClick()
    private fun type(label: String, text: String) = rule.onAllNodes(hasSetTextAction() and (hasText(label, substring = true) or hasContentDescription(label, substring = true))).onFirst().performScrollTo().performTextInput(text)
    private fun open() { scenario = ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)) }
    private fun vm(): JournalViewModel { lateinit var vm: JournalViewModel; scenario!!.onActivity { vm = ViewModelProvider(it)[JournalViewModel::class.java] }; return vm }
    private fun put(data: JournalData) = runBlocking { app.repository.replaceAll(data) }
    private fun file(name: String) = app.media.add(name.substringAfterLast('.')) { it.writeText(name) }.name

    /** 라이브러리가 첫 시험의 앱을 붙들고 있어, 그대로 두면 다음 시험의 뷰모델이 옛 앱을 본다. */
    private fun forgetOldApp() = ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance").apply { isAccessible = true }.set(null, null)

    @Before fun empty() { forgetOldApp(); put(JournalData()); app.settings.update { Settings() }; app.media.deleteUnused(emptySet()) }
    @After fun close() { scenario?.close() }

    @Test
    fun writeTheFirstLetterToANewPersonWithoutASaveButton() {
        open()
        waitFor("누구에게 남길까요?")
        tap("받을 사람 적기")
        waitFor("이름이나 부르는 말")
        tap("저장")
        waitFor("이름을 적어 주세요")
        type("이름이나 부르는 말", "민준")
        type("생일", "210912")
        tap("저장")
        waitUntil { it.people.map { p -> p.name to p.birthday } == listOf("민준" to "2021-09-12") }
        waitFor("첫 글을 남겨 보세요")
        tap("글 쓰기")
        waitFor("다 썼어요")
        type("하고 싶은 말", "오늘 눈이 왔다")
        // 단추를 누르지 않아도 저장된다.
        waitUntil { it.letters.singleOrNull()?.body == "오늘 눈이 왔다" }
        assertEquals(1, data().addresses.size)
        type("제목", "첫눈")
        tap("다 썼어요")
        waitFor("민준에게")
        assertEquals("첫눈" to "오늘 눈이 왔다", data().letters.single().let { it.title to it.body })
    }

    @Test
    fun aNewPersonIsChosenWhenTheLastOneWasDeleted() {
        put(JournalData(people = listOf(Person(7, "민준"))))
        app.settings.update { it.copy(lastPeople = setOf(7)) }
        open()
        waitFor("첫 글을 남겨 보세요")
        vm().deletePerson(data().people.single())
        waitFor("누구에게 남길까요?")
        tap("받을 사람 적기")
        waitFor("이름이나 부르는 말")
        type("이름이나 부르는 말", "서연")
        tap("저장")
        waitFor("첫 글을 남겨 보세요")
        tap("글 쓰기")
        waitFor("다 썼어요")
        assertEquals(data().people.single().id, data().addresses.single().personId)
    }

    @Test
    fun leavingAnEmptyLetterLeavesNothingBehind() {
        put(JournalData(people = listOf(Person(1, "민준"))))
        open()
        waitFor("첫 글을 남겨 보세요")
        tap("글 쓰기")
        waitFor("다 썼어요")
        assertEquals(1, data().letters.size)
        Espresso.pressBack()
        waitUntil { it.letters.isEmpty() }
        waitFor("첫 글을 남겨 보세요")
    }

    @Test
    fun addingAPersonWhileWritingKeepsTheLetter() {
        open()
        waitFor("누구에게 남길까요?")
        tap("글 쓰기")
        waitFor("다 썼어요")
        tap("받을 사람")
        waitFor("이름이나 부르는 말")
        type("이름이나 부르는 말", "서연")
        tap("저장")
        waitFor("다 썼어요")
        waitUntil { it.addresses.size == 1 && it.letters.size == 1 }
        type("하고 싶은 말", "안녕")
        tap("다 썼어요")
        waitFor("서연에게")
    }

    @Test
    fun sealTearAndSealAgain() {
        put(JournalData(listOf(Person(1, "민준", birthday = "2021-09-12")), listOf(Letter(1, "비밀 이야기", "바다", "2026-01-01")), listOf(com.jeiel.daddyheartjournal.data.Address(1, 1))))
        open()
        waitFor("비밀 이야기")
        tap("비밀 이야기")
        waitFor("바다")
        tapIcon("더 하기")
        waitFor("봉하기")
        tap("봉하기")
        waitFor("언제 열까요?")
        tap("10년 뒤")
        tap("봉하기")
        val until = Days.plusMonths(today, 120)
        waitUntil { it.letters.single().sealedUntil == until }
        waitGone("비밀 이야기")
        tap("봉한 편지")
        waitFor("기다리는 편지")
        tap("민준에게")
        waitFor("남았어요")
        assertFalse("비밀" in shown() || "바다" in shown())
        tap("지금 뜯기")
        waitFor("지금 뜯을까요?")
        tap("뜯기")
        waitUntil { !it.letters.single().isSealed }
        waitFor("바다")
        tap("되돌리기")
        waitUntil { it.letters.single().sealedUntil == until }
    }

    @Test
    fun aLetterWhoseDayHasComeOpensAndStaysOpen() {
        put(JournalData(letters = listOf(Letter(1, "작년의 나", "잘 지내?", "2025-01-01", sealedUntil = today))))
        open()
        waitFor("오늘 열 수 있는 편지")
        tap("오늘 열 수 있는 편지")
        waitFor("이제 열 수 있어요")
        tap("봉투 열기")
        waitFor("잘 지내?")
        assertEquals(today, data().letters.single().openedOn)
        Espresso.pressBack()
        waitFor("작년의 나")
    }

    @Test
    fun answeringAQuestionMarksItAnswered() {
        val question = Questions.groups[0].questions[0]
        open()
        waitFor("질문 고르기".take(2))
        tap("질문")
        waitFor(question)
        tap(question)
        waitFor("다 썼어요")
        type("답을 적어 주세요", "마당이 있었다")
        tap("다 썼어요")
        waitFor("${Questions.count}개 가운데 1개에 답했어요")
        assertEquals(question, data().letters.single().question)
    }

    @Test
    fun deletedLetterComesBackWithItsVoiceAndPicture() {
        val voice = file("a.m4a"); val picture = file("b.jpg")
        put(JournalData(letters = listOf(Letter(1, "바다", date = "2026-01-01")), voices = listOf(Voice(1, 1, voice, 3000, "123")), pictures = listOf(Picture(1, 1, picture))))
        val before = data()
        open()
        waitFor("바다")
        tap("바다")
        waitFor("2026년 1월 1일")
        tapIcon("더 하기")
        waitFor("지우기")
        tap("지우기")
        waitFor("이 글을 지울까요?")
        rule.onAllNodesWithText("지우기").fetchSemanticsNodes().size.let { rule.onAllNodesWithText("지우기")[it - 1].performClick() }
        waitUntil { it.letters.isEmpty() }
        waitFor("되돌리기")
        tap("되돌리기")
        waitUntil { it == before }
        assertTrue(app.media.file(voice).exists() && app.media.file(picture).exists())
    }

    @Test
    fun backupReplacesEverythingAndLeavesNoStrayFiles() {
        put(JournalData(listOf(Person(1, "민준")), listOf(Letter(1, "바다", date = "2026-01-01")), voices = listOf(Voice(1, 1, file("a.m4a"), 3000, "123"))))
        val saved = data()
        val backup = Uri.fromFile(File(app.cacheDir, "backup.zip"))
        open()
        waitFor("바다")
        vm().createBackup(backup)
        waitFor("백업했어요")
        put(JournalData(letters = listOf(Letter(5, "다른 글", date = "2026-02-01")), pictures = listOf(Picture(9, 5, file("c.jpg")))))
        waitFor("다른 글")
        vm().openBackup(backup)
        waitFor("이 백업으로 되살릴까요?")
        tap("되살리기")
        waitUntil { it.letters == saved.letters && it.people == saved.people }
        val back = data().voices.single()
        assertEquals(saved.voices.single().copy(file = back.file), back)
        assertEquals("a.m4a", app.media.file(back.file).readText())
        wait("남은 파일 정리") { File(app.filesDir, "media").list()!!.toList() == listOf(back.file) }
        assertFalse(File(app.cacheDir, "restore").exists())
    }

    /** 되살리기를 누르면 창이 닫히면서 취소도 불린다. 그 취소가 되살리기보다 먼저 돌아도 풀어 둔 파일이 남아 있어야 한다. */
    @Test
    fun closingTheDialogAfterConfirmingKeepsTheUnpackedFiles() {
        put(JournalData(letters = listOf(Letter(1, "바다", date = "2026-01-01")), voices = listOf(Voice(1, 1, file("a.m4a"), 3000, "123"))))
        val backup = Uri.fromFile(File(app.cacheDir, "backup.zip"))
        open()
        vm().createBackup(backup)
        waitFor("백업했어요")
        vm().openBackup(backup)
        waitFor("이 백업으로 되살릴까요?")
        val unpacked = File(app.cacheDir, "restore")
        val before = app.scope.coroutineContext.job.children.toSet()
        val vm = vm()
        scenario!!.onActivity { vm.restoreRequest.value = null; vm.cancelRestore() }
        runBlocking { (app.scope.coroutineContext.job.children.toSet() - before).toList().joinAll() }
        assertTrue(unpacked.walk().any { it.isFile })
    }
}
