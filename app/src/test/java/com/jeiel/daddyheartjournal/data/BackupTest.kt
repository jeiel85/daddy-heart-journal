package com.jeiel.daddyheartjournal.data

import android.app.Application
import com.jeiel.daddyheartjournal.domain.BackupFormatException
import com.jeiel.daddyheartjournal.domain.BackupJson
import com.jeiel.daddyheartjournal.ui.Samples
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var media: MediaFiles
    private lateinit var out: File
    private val data = Samples.data

    @Before
    fun prepare() {
        media = MediaFiles(folder.newFolder("media"))
        out = folder.newFolder("out")
        data.files.forEach { media.file(it).writeBytes(it.toByteArray()) }
    }

    private fun zip(d: JournalData = data) = ByteArrayOutputStream().also { BackupZip.write(it, d, media, 0) }.toByteArray()
    private fun refused(bytes: ByteArray) { assertThrows(BackupFormatException::class.java) { BackupZip.read(bytes.inputStream(), out) } }

    @Test
    fun everythingComesBackIncludingSealedLettersAndVoices() {
        assertEquals(data, BackupZip.read(zip().inputStream(), out))
        data.files.forEach { assertArrayEquals(it.toByteArray(), File(out, it).readBytes()) }
    }

    @Test
    fun missingFilesAreLeftOutAndCounted() {
        media.file("ride.m4a").delete()
        val bytes = ByteArrayOutputStream()
        assertEquals(1, BackupZip.write(bytes, data, media, 0))
        assertEquals(data.voices.filter { it.file != "ride.m4a" }, BackupZip.read(bytes.toByteArray().inputStream(), out).voices)
    }

    @Test
    fun brokenOrForeignFilesAreRefused() {
        refused("아무 글".toByteArray())
        refused(ByteArrayOutputStream().also { ZipOutputStream(it).use { z -> z.putNextEntry(ZipEntry("log.json")); z.write("{}".toByteArray()) } }.toByteArray())
        zip().let { refused(it.copyOf(it.size / 2)) }
        refused(ByteArrayOutputStream().also { ZipOutputStream(it).use { z -> z.putNextEntry(ZipEntry("journal.json")); z.write(BackupJson.write(data, 0).toByteArray()) } }.toByteArray())
    }

    @Test
    fun contentsThatDoNotFitTogetherAreRefused() {
        fun bad(d: JournalData) { assertThrows(BackupFormatException::class.java) { BackupJson.read(BackupJson.write(d, 0)) } }
        bad(data.copy(voices = listOf(Voice(1, 9, "../../databases/journal.m4a", 1))))
        bad(data.copy(pictures = listOf(Picture(1, 99, "a.jpg"))))
        bad(data.copy(addresses = listOf(Address(9, 77))))
        bad(data.copy(letters = listOf(Letter(9, date = "2026-13-01")), addresses = emptyList(), voices = emptyList(), pictures = emptyList()))
        assertThrows(BackupFormatException::class.java) { BackupJson.read(BackupJson.write(data, 0).replace("\"version\":1", "\"version\":2")) }
    }

    @Test
    fun aFailedWriteLeavesNoFileBehind() {
        assertThrows(IOException::class.java) { media.add("m4a") { it.writeText("반쯤"); throw IOException("끊김") } }
        assertThrows(IOException::class.java) { media.add("jpg") { } }
        assertEquals(data.files.toSet(), folder.root.resolve("media").list()!!.toSet())
        media.deleteUnused(setOf("park.jpg"))
        assertFalse(media.file("ride.m4a").exists())
        assertEquals(true, media.file("park.jpg").exists())
    }
}
