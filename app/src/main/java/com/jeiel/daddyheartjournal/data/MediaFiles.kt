package com.jeiel.daddyheartjournal.data

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/**
 * 앱 전용 폴더에 있는 사진과 목소리 파일.
 * 끝까지 쓴 뒤에 이름을 바꿔, 중간에 실패해도 잘린 파일이 기록에 이어지지 않는다.
 */
class MediaFiles(private val folder: File) {
    fun file(name: String): File = File(folder, name)

    fun add(extension: String, write: (File) -> Unit): File {
        if (!folder.isDirectory && !folder.mkdirs() && !folder.isDirectory) throw IOException("파일을 둘 폴더를 만들지 못함")
        val temp = File(folder, "${UUID.randomUUID()}$TEMP")
        try {
            write(temp)
            if (temp.length() == 0L) throw IOException("빈 파일")
            return File(folder, "${UUID.randomUUID()}.$extension").also { if (!temp.renameTo(it)) throw IOException("이름을 바꾸지 못함") }
        } finally {
            temp.delete()
        }
    }

    fun add(extension: String, input: InputStream): File = add(extension) { temp -> temp.outputStream().use { input.copyTo(it) } }

    /** 기록에 없는 파일을 지운다. 지우거나 되살리다 앱이 죽으면 남을 수 있다. */
    fun deleteUnused(used: Set<String>) { folder.listFiles()?.filter { it.isFile && it.name !in used }?.forEach { it.delete() } }

    private companion object { const val TEMP = ".tmp" }
}
