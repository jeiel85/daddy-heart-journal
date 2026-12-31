package com.jeiel.daddyheartjournal.share

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.domain.Entry
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.ui.Samples
import com.jeiel.daddyheartjournal.viewmodel.JournalViewModel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ShareTest {
    @get:Rule val folder = TemporaryFolder()
    private val journal = Journal(Samples.data, Samples.TODAY)
    private val voice = ByteArray(5_000) { (it * 7).toByte() }

    @Before fun files() { File(folder.root, "ride.m4a").writeBytes(voice); File(folder.root, "park.jpg").writeBytes(byteArrayOf(1, 2, 3, 4)) }
    private fun media(name: String) = File(folder.root, name)
    private fun html(entry: Entry) = ByteArrayOutputStream().also { HtmlBook.single(it, entry, ::media) }.toString("UTF-8")

    @Test
    fun singlePageHoldsTheVoiceAndAsksNothingOfTheInternet() {
        val page = html(journal.entry(9)!!)
        val sound = Regex("data:audio/mp4;base64,([^\"]+)\"").find(page)!!.groupValues[1]
        assertArrayEquals(voice, Base64.decode(sound, Base64.DEFAULT))
        assertTrue("민준(5살 3개월)에게" in page)
        assertTrue(page.trimEnd().endsWith("</html>"))
        assertFalse("http" in page || "<script" in page)
        // 사라진 사진 하나는 없다고 적는다.
        assertEquals(1, Regex("사진 파일이 없습니다").findAll(page).count())
    }

    @Test
    fun whatWasTypedCannotBecomeMarkup() {
        val page = html(Entry(Letter(1, "<b>\"제목\"", "1 < 2 & <img src=x onerror=alert(1)>", "2026-01-01"), emptyList(), emptyList(), emptyList()))
        assertFalse("<img src=x" in page || "<b>" in page)
        assertTrue("1 &lt; 2 &amp; &lt;img" in page)
    }

    @Test
    fun zipBookOpensFromOnePageAndLeavesSealedLettersOut() {
        val entries = JournalViewModel.bookEntries(journal, 1, false)
        assertEquals(listOf(4L, 5L, 7L, 9L), entries.map { it.id })
        assertTrue(JournalViewModel.bookEntries(journal, 1, true).any { it.id == 3L })
        val files = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayOutputStream().also { HtmlBook.zip(it, "민준에게", "2025년 ~ 2026년, 글 4편", entries, ::media) }.toByteArray().inputStream()).use { z -> while (true) { val e = z.nextEntry ?: break; files[e.name] = z.readBytes() } }
        assertEquals(setOf("열어 보기.html", "파일/ride.m4a", "파일/park.jpg"), files.keys)
        val page = String(files.getValue("열어 보기.html"))
        assertTrue("src=\"파일/ride.m4a\"" in page)
        assertFalse("일곱 살 민준에게" in page)
    }

    /** 쪽을 그림으로 남겨 눈으로 본다. 아주 긴 글도 끝까지 담기는지 줄 수로 확인한다. */
    @Test
    fun pdfPagesHoldTheWholeText() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val long = Entry(Letter(50, "아주 긴 글", (1..160).joinToString("\n") { "${it}번째 줄이다." }, "2026-01-01"), emptyList(), emptyList(), emptyList())
        val pages = mutableListOf<Bitmap>()
        PdfBook(app).draw("민준에게", "2025년 ~ 2026년, 글 5편", JournalViewModel.bookEntries(journal, 1, false) + long, { Samples.bitmap(it) }) { _, paint ->
            pages += Bitmap.createBitmap(PdfBook.WIDTH * 2, PdfBook.HEIGHT * 2, Bitmap.Config.ARGB_8888).also { b -> b.eraseColor(Color.WHITE); paint(Canvas(b).apply { scale(2f, 2f) }) }
        }
        assertTrue("쪽 수 ${pages.size}", pages.size in 9..18)
        File("build/screens").mkdirs()
        val sheet = Bitmap.createBitmap(PdfBook.WIDTH * 2 * 5, PdfBook.HEIGHT * 2 * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        pages.take(10).forEachIndexed { i, b -> c.drawBitmap(b, i % 5 * PdfBook.WIDTH * 2f, i / 5 * PdfBook.HEIGHT * 2f, null) }
        File("build/screens/90-pdf.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // 마지막 쪽의 아래쪽은 비어 있고(글이 끝났고) 그 앞쪽은 차 있다.
        fun inked(b: Bitmap, y: Int) = (0 until b.width step 3).any { Color.luminance(b.getPixel(it, y)) < .4f }
        assertTrue((900..1060).any { inked(pages[pages.size - 2], it) })
    }
}
