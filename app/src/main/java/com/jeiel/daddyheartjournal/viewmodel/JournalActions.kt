package com.jeiel.daddyheartjournal.viewmodel

import android.net.Uri
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.Picture
import com.jeiel.daddyheartjournal.data.Settings
import com.jeiel.daddyheartjournal.data.Voice
import java.io.File

/** 화면 아래에 잠깐 뜨는 알림. [undo]가 있으면 되돌리기 단추가 붙고, 누르지 않고 사라지면 [gone]을 부른다. */
class Notice(val text: String, val undo: (() -> Unit)? = null, val gone: (() -> Unit)? = null)

/** 녹음하는 중. [levels]는 0.1초마다 잰 소리 크기(0~9)다. */
data class Recording(val letterId: Long, val millis: Long = 0, val levels: List<Int> = emptyList(), val paused: Boolean = false)

/** 다른 앱에 건넬 파일. */
class Share(val file: File, val type: String)

/** 화면이 부탁할 수 있는 일. 저장이 실패하면 알림을 띄우고 done은 부르지 않는다. */
interface JournalActions {
    /** 빈 글을 하나 만들고 그 번호를 돌려준다. [people]이 null이면 지난번에 고른 사람에게 쓴다. */
    fun newLetter(question: String, people: Set<Long>?, then: (Long) -> Unit)
    fun saveText(id: Long, title: String, body: String)
    /** 쓰는 화면을 나올 때. 마지막 내용을 저장하고, 아무것도 적지 않았으면 치운다. */
    fun leave(id: Long, title: String, body: String)
    fun setDate(id: Long, date: String)
    fun setTags(id: Long, tags: String)
    fun clearQuestion(id: Long)
    fun setPeople(id: Long, people: Set<Long>)
    fun seal(id: Long, until: String, done: () -> Unit)
    fun openSeal(letter: Letter)
    fun unseal(letter: Letter)
    fun deleteLetter(letter: Letter)

    fun savePerson(person: Person, done: (Long) -> Unit)
    fun deletePerson(person: Person)

    fun startRecording(letterId: Long)
    fun pauseRecording()
    fun resumeRecording()
    fun finishRecording()
    fun dropRecording()
    fun toggle(voice: Voice)
    fun seek(voice: Voice, fraction: Float)
    fun stopPlaying()
    fun deleteVoice(voice: Voice)
    fun addPictures(letterId: Long, uris: List<Uri>)
    fun deletePicture(picture: Picture)

    fun shareHtml(id: Long)
    fun sharePdf(id: Long)
    fun shareVoice(voice: Voice)
    fun exportZip(uri: Uri, personId: Long, withSealed: Boolean)
    fun exportPdf(uri: Uri, personId: Long, withSealed: Boolean)

    fun createBackup(uri: Uri)
    fun openBackup(uri: Uri)
    fun confirmRestore()
    fun cancelRestore()
    fun clearAll()
    fun updateSettings(change: (Settings) -> Settings)
    fun notify(text: String)
}
