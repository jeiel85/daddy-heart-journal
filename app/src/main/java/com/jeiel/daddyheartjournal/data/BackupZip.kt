package com.jeiel.daddyheartjournal.data

import com.jeiel.daddyheartjournal.domain.BackupFormatException
import com.jeiel.daddyheartjournal.domain.BackupJson
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 글과 사진, 목소리를 함께 담는 백업 파일(zip). 첫 항목이 글이고 그 뒤로 파일이 온다. */
object BackupZip {
    private const val BOOK = "journal.json"
    private const val MEDIA = "media/"
    private const val MAX_BOOK = 50L * 1024 * 1024
    private const val MAX_FILE = 1024L * 1024 * 1024

    /** 사라진 파일은 빼고 담는다. 담지 못한 수를 돌려준다. */
    fun write(out: OutputStream, data: JournalData, media: MediaFiles, now: Long): Int {
        val kept = data.copy(voices = data.voices.filter { media.file(it.file).isFile }, pictures = data.pictures.filter { media.file(it.file).isFile })
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(BOOK))
            zip.write(BackupJson.write(kept, now).toByteArray())
            zip.closeEntry()
            // 사진과 목소리는 이미 압축돼 있어 다시 줄지 않는다.
            zip.setLevel(0)
            kept.files.forEach { name ->
                zip.putNextEntry(ZipEntry(MEDIA + name))
                media.file(name).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return data.files.size - kept.files.size
    }

    /** [folder]에 파일을 풀고 기록을 돌려준다. 기록에 적힌 파일이 하나라도 없으면 받지 않는다. */
    fun read(input: InputStream, folder: File): JournalData = try {
        ZipInputStream(input.buffered()).use { zip ->
            if (zip.nextEntry?.name != BOOK) throw BackupFormatException("이 앱에서 만든 백업 파일이 아니에요")
            val text = ByteArrayOutputStream().also { zip.copyTo(it, MAX_BOOK) }
            val data = BackupJson.read(String(text.toByteArray(), Charsets.UTF_8))
            // 이름은 BackupJson이 확인했다. 목록에 없는 이름은 풀지 않으므로 다른 곳에 파일이 생기지 않는다.
            val waiting = data.files.toMutableSet()
            while (true) {
                val name = (zip.nextEntry ?: break).name.removePrefix(MEDIA)
                if (waiting.remove(name)) File(folder, name).outputStream().use { zip.copyTo(it, MAX_FILE) }
            }
            if (waiting.isNotEmpty()) throw BackupFormatException("백업 파일에 사진이나 목소리 ${waiting.size}개가 빠져 있어요")
            data
        }
    } catch (e: ZipException) {
        throw BackupFormatException("백업 파일이 깨졌거나 다른 파일이에요")
    } catch (e: EOFException) {
        throw BackupFormatException("백업 파일이 중간에 잘렸어요")
    }

    private fun InputStream.copyTo(out: OutputStream, max: Long) {
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val n = read(buffer)
            if (n < 0) return
            total += n
            if (total > max) throw BackupFormatException("백업 파일의 내용이 너무 커요")
            out.write(buffer, 0, n)
        }
    }
}
