package com.jeiel.daddyheartjournal.viewmodel

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel.daddyheartjournal.JournalApp
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.OpenedBackup
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.PhotoImages
import com.jeiel.daddyheartjournal.data.Picture
import com.jeiel.daddyheartjournal.data.Settings
import com.jeiel.daddyheartjournal.data.Voice
import com.jeiel.daddyheartjournal.domain.BackupFormatException
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Entry
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.share.HtmlBook
import com.jeiel.daddyheartjournal.share.PdfBook
import com.jeiel.daddyheartjournal.ui.components.FilePhotoLoader
import com.jeiel.daddyheartjournal.voice.Player
import com.jeiel.daddyheartjournal.voice.Recorder
import com.jeiel.daddyheartjournal.voice.VoiceFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class JournalViewModel(application: Application) : AndroidViewModel(application), JournalActions {
    private val app = application as JournalApp
    private val repository = app.repository
    private val today = MutableStateFlow(Days.today())

    /** 처음 읽는 동안은 null이다. 빈 기록과 구별해 첫 화면이 깜빡이지 않게 한다. */
    val journal: StateFlow<Journal?> = combine(repository.data, today, ::Journal)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<Settings> = app.settings.settings
    val photos = FilePhotoLoader(app.media)

    private val noticeChannel = Channel<Notice>(Channel.BUFFERED)
    val notices = noticeChannel.receiveAsFlow()
    private val shareChannel = Channel<Share>(Channel.BUFFERED)
    val shares = shareChannel.receiveAsFlow()

    val restoreRequest = MutableStateFlow<OpenedBackup?>(null)

    /** 홈 화면의 '말로 남기기'로 열었을 때. 잠금을 풀고 나서 처리한다. */
    val recordRequest = MutableStateFlow(false)

    private val recorder = Recorder(app)
    private var recordFile: File? = null
    private var recordTicker: Job? = null
    val recording = MutableStateFlow<Recording?>(null)

    private val player = Player(app, viewModelScope)
    val playing = player.playing

    init {
        // 새 글을 만드는 일보다 먼저 차례를 잡는다. 늦으면 막 만든 빈 글을 치워 버린다.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val saved = app.lock.withLock {
                    io {
                        val saved = recoverRecordings()
                        repository.deleteBlank()
                        app.files.discard()
                        app.files.clearShared()
                        app.media.deleteUnused(repository.snapshot().files.toSet())
                        app.syncOutside()
                        saved
                    }
                }
                if (saved > 0) say("끝맺지 못한 녹음 ${saved}개를 되찾았어요")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "앱을 여는 정리를 마치지 못함", e)
            }
        }
    }

    /** 녹음하다 앱이 죽었으면 남은 파일을 그 글에 붙인다. 글이 없으면 새 글을 만든다. */
    private suspend fun recoverRecordings(): Int {
        val files = app.recordingFolder.listFiles().orEmpty()
        if (files.isEmpty()) return 0
        val letters = repository.snapshot().letters.map { it.id }.toSet()
        return files.count { file ->
            try {
                val id = file.name.split('-').getOrNull(1)?.toLongOrNull()?.takeIf { it in letters } ?: repository.addLetter(Letter(date = Days.ofMillis(file.lastModified())), emptySet())
                keepVoice(file, id, "")
                true
            } catch (e: Exception) {
                Log.w(TAG, "남은 녹음을 읽지 못함", e)
                // 소리가 거의 없는 조각은 버리고, 나머지는 다음에 다시 해 보게 둔다.
                if (file.length() < 2_000) file.delete()
                false
            }
        }
    }

    private suspend fun keepVoice(raw: File, letterId: Long, levels: String) {
        var millis = 0L
        val saved = app.media.add("m4a") { millis = VoiceFiles.finish(raw, it) }
        try {
            repository.addVoice(Voice(letterId = letterId, file = saved.name, millis = millis, levels = levels))
        } catch (e: Exception) {
            saved.delete()
            throw e
        }
        raw.delete()
    }

    /** 앱을 열어 둔 채 날이 바뀌면 오늘을 다시 정한다. */
    fun refreshToday() { today.value = Days.today() }

    /** 앱이 화면에서 사라질 때. 뒤에 있는 앱에는 마이크 소리가 들어오지 않으므로 녹음도 잠시 멈춘다. */
    fun leaveScreen() { pauseRecording(); player.pause() }

    private fun work(failure: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, failure, e)
                noticeChannel.send(Notice(if (e is BackupFormatException) e.message.orEmpty() else failure))
            } catch (e: OutOfMemoryError) {
                // 아주 큰 사진을 고르면 메모리가 모자랄 수 있다. 앱을 죽이지 않고 알린다.
                Log.e(TAG, failure, e)
                noticeChannel.send(Notice("사진이 너무 커서 처리하지 못했어요"))
            }
        }
    }

    /** 기록을 바꾸는 일. 부탁한 차례대로 하나씩 하고, 끝나면 알림을 맞춘다. */
    private fun write(failure: String = "저장하지 못했어요", block: suspend () -> Unit) = work(failure) { app.lock.withLock { io { block(); app.changed() } } }

    private suspend fun say(text: String, undo: (() -> Unit)? = null, gone: (() -> Unit)? = null) = noticeChannel.send(Notice(text, undo, gone))
    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }
    private suspend fun ui(block: () -> Unit) = withContext(Dispatchers.Main) { block() }

    /** 되돌릴 수 있는 동안만 파일을 남겨 둔다. 그사이 앱이 꺼지면 다음에 열 때 지운다. */
    private fun forget(files: List<String>) {
        app.scope.launch { app.lock.withLock { val used = repository.snapshot().files.toSet(); files.filter { it !in used }.forEach { app.media.file(it).delete() } } }
    }

    override fun newLetter(question: String, people: Set<Long>?, then: (Long) -> Unit) = write("새 글을 만들지 못했어요") {
        val known = repository.snapshot().people.map { it.id }.toSet()
        val id = repository.addLetter(Letter(date = today.value, question = question, updatedAt = System.currentTimeMillis()), (people ?: settings.value.lastPeople).filter { it in known })
        ui { then(id) }
    }

    override fun saveText(id: Long, title: String, body: String) = write { repository.setText(id, title, body, System.currentTimeMillis()) }

    override fun leave(id: Long, title: String, body: String) {
        if (recording.value?.letterId == id) finishRecording()
        player.stop()
        write { repository.setText(id, title, body, System.currentTimeMillis()); repository.deleteBlank(id) }
    }

    override fun setDate(id: Long, date: String) = write { repository.setDate(id, date, System.currentTimeMillis()) }
    override fun setTags(id: Long, tags: String) = write { repository.setTags(id, tags, System.currentTimeMillis()) }
    override fun clearQuestion(id: Long) = write { repository.setQuestion(id, "") }

    override fun setPeople(id: Long, people: Set<Long>) = write {
        repository.setPeople(id, people)
        app.settings.update { it.copy(lastPeople = people) }
    }

    override fun seal(id: Long, until: String, done: () -> Unit) = write("봉하지 못했어요") { repository.seal(id, until); ui(done); say("${Days.long(until)}까지 봉했어요") }
    override fun openSeal(letter: Letter) = write("열지 못했어요") { repository.open(letter, today.value) }
    override fun unseal(letter: Letter) = write("봉투를 뜯지 못했어요") {
        repository.unseal(letter.id)
        say("봉투를 뜯었어요", { write("되돌리지 못했어요") { repository.seal(letter.id, letter.sealedUntil) } })
    }

    override fun deleteLetter(letter: Letter) = write("지우지 못했어요") {
        val removed = repository.deleteLetter(letter)
        say("글을 지웠어요", { write("되돌리지 못했어요") { repository.putBack(removed) } }) { forget(removed.files) }
    }

    override fun savePerson(person: Person, done: (Long) -> Unit) = write {
        // 지난번에 고른 사람이 없거나 모두 지워졌으면 새로 적은 사람을 골라 둔다.
        val known = repository.snapshot().people.map { it.id }.toSet()
        val id = repository.savePerson(person)
        if (person.id == 0L && settings.value.lastPeople.none { it in known }) app.settings.update { it.copy(lastPeople = setOf(id)) }
        ui { done(id) }
    }

    override fun deletePerson(person: Person) = write("지우지 못했어요") {
        val removed = repository.deletePerson(person)
        say("${person.name}을(를) 지웠어요. 쓴 글은 남아 있어요", { write("되돌리지 못했어요") { repository.putBack(removed) } })
    }

    override fun startRecording(letterId: Long) {
        if (recording.value != null) return
        player.stop()
        app.recordingFolder.mkdirs()
        val file = File(app.recordingFolder, "rec-$letterId-${System.currentTimeMillis()}.aac")
        if (!recorder.start(file)) {
            file.delete()
            notify("녹음을 시작하지 못했어요. 다른 앱이 마이크를 쓰고 있는지 봐 주세요")
            return
        }
        recordFile = file
        recording.value = Recording(letterId)
        listen()
    }

    private fun listen() {
        recorder.loudness()
        recordTicker = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (true) {
                delay(100)
                val now = SystemClock.elapsedRealtime()
                recording.value = recording.value?.let { it.copy(millis = it.millis + now - last, levels = it.levels + VoiceFiles.level(recorder.loudness())) }
                last = now
            }
        }
    }

    override fun pauseRecording() {
        val now = recording.value?.takeIf { !it.paused } ?: return
        recordTicker?.cancel()
        recorder.pause()
        recording.value = now.copy(paused = true)
    }

    override fun resumeRecording() {
        val now = recording.value?.takeIf { it.paused } ?: return
        recorder.resume()
        recording.value = now.copy(paused = false)
        listen()
    }

    override fun finishRecording() {
        val done = recording.value ?: return
        val file = endRecording() ?: return
        write("녹음을 저장하지 못했어요. 앱을 다시 열면 한 번 더 해 볼게요") { keepVoice(file, done.letterId, VoiceFiles.squeeze(done.levels)) }
    }

    override fun dropRecording() { endRecording()?.delete() }

    private fun endRecording(): File? {
        recordTicker?.cancel()
        recorder.stop()
        recording.value = null
        return recordFile.also { recordFile = null }
    }

    override fun toggle(voice: Voice) {
        if (recording.value != null) return
        if (!player.toggle(voice.id, app.media.file(voice.file))) notify("이 녹음을 열지 못했어요")
    }

    override fun seek(voice: Voice, fraction: Float) = player.seek(voice.id, fraction)
    override fun stopPlaying() = player.stop()

    override fun deleteVoice(voice: Voice) {
        player.stop()
        write("지우지 못했어요") {
            repository.deleteVoice(voice)
            say("녹음을 지웠어요", { write("되돌리지 못했어요") { repository.addVoice(voice) } }) { forget(listOf(voice.file)) }
        }
    }

    override fun addPictures(letterId: Long, uris: List<Uri>) = write("사진을 넣지 못했어요") {
        var failed = 0
        val files = uris.mapNotNull { uri ->
            runCatching { app.media.add("jpg") { it.writeBytes(PhotoImages.clean(app.files.read(uri))) } }
                .onFailure { Log.w(TAG, "고른 사진을 읽지 못함", it); failed++ }.getOrNull()
        }
        try {
            repository.addPictures(files.map { Picture(letterId = letterId, file = it.name) })
        } catch (e: Exception) {
            files.forEach { it.delete() }
            throw e
        }
        if (failed > 0) say("사진 ${failed}장은 읽을 수 없었어요")
    }

    override fun deletePicture(picture: Picture) = write("지우지 못했어요") {
        repository.deletePicture(picture)
        say("사진을 뺐어요", { write("되돌리지 못했어요") { repository.addPictures(listOf(picture)) } }) { forget(listOf(picture.file)) }
    }

    private suspend fun entry(id: Long): Entry = Journal(repository.snapshot(), today.value).entry(id) ?: throw IllegalStateException("없는 글")
    private fun picture(name: String) = PhotoImages.load(app.media.file(name), 1400)

    override fun shareHtml(id: Long) = work("보낼 파일을 만들지 못했어요") {
        val file = io {
            val e = entry(id)
            app.files.shareFile("${HtmlBook.fileName(e.letter, e.headline)}.html").also { HtmlBook.single(it.outputStream().buffered(), e, app.media::file) }
        }
        shareChannel.send(Share(file, "text/html"))
    }

    override fun sharePdf(id: Long) = work("보낼 파일을 만들지 못했어요") {
        val file = io {
            val e = entry(id)
            app.files.shareFile("${HtmlBook.fileName(e.letter, e.headline)}.pdf").also { PdfBook(app).write(it.outputStream().buffered(), e.headline, "", listOf(e), ::picture) }
        }
        shareChannel.send(Share(file, "application/pdf"))
    }

    override fun shareVoice(voice: Voice) = work("보낼 파일을 만들지 못했어요") {
        val file = io {
            val e = entry(voice.letterId)
            app.files.shareFile("${HtmlBook.fileName(e.letter, e.headline)}.m4a").also { app.media.file(voice.file).copyTo(it, overwrite = true) }
        }
        shareChannel.send(Share(file, "audio/mp4"))
    }

    private class Book(val title: String, val subtitle: String, val entries: List<Entry>)

    private suspend fun book(personId: Long, withSealed: Boolean): Book {
        val journal = Journal(repository.snapshot(), today.value)
        val entries = bookEntries(journal, personId, withSealed)
        val years = listOf(entries.first(), entries.last()).map { it.letter.date.take(4) + "년" }.distinct().joinToString(" ~ ")
        return Book(journal.person(personId)?.let { "${it.name}에게" } ?: "아빠의 기록장", "$years, 글 ${entries.size}편", entries)
    }

    override fun exportZip(uri: Uri, personId: Long, withSealed: Boolean) = work("책을 만들지 못했어요. 저장할 자리가 넉넉한지 봐 주세요") {
        io { app.lock.withLock { val b = book(personId, withSealed); HtmlBook.zip(app.files.output(uri), b.title, b.subtitle, b.entries, app.media::file) } }
        say("웹 문서로 저장했어요. 압축을 풀고 '열어 보기.html'을 열면 돼요")
    }

    override fun exportPdf(uri: Uri, personId: Long, withSealed: Boolean) = work("PDF를 만들지 못했어요") {
        io { val b = book(personId, withSealed); PdfBook(app).write(app.files.output(uri).buffered(), b.title, b.subtitle, b.entries, ::picture) }
        say("PDF로 저장했어요")
    }

    override fun createBackup(uri: Uri) = work("백업하지 못했어요. 저장할 자리가 넉넉한지 봐 주세요") {
        val now = System.currentTimeMillis()
        val missing = io { app.lock.withLock { app.files.writeBackup(uri, repository.snapshot(), now) } }
        app.settings.update { it.copy(lastBackupAt = now) }
        say(if (missing == 0) "백업했어요" else "백업했어요. 사라진 사진이나 목소리 ${missing}개는 담지 못했어요")
    }

    override fun openBackup(uri: Uri) = work("백업 파일을 읽지 못했어요") { restoreRequest.value = io { app.lock.withLock { app.files.open(uri) } } }

    override fun confirmRestore() {
        val backup = restoreRequest.value ?: return
        restoreRequest.value = null
        player.stop()
        write("되살리지 못했어요. 기록은 그대로예요") {
            // 새 파일을 먼저 들여놓고 기록을 바꾼 다음 옛 파일을 지운다. 중간에 실패해도 지금 기록은 온전하다.
            val before = repository.snapshot()
            try {
                repository.replaceAll(app.files.adopt(backup))
            } catch (e: Exception) {
                app.media.deleteUnused(before.files.toSet())
                throw e
            } finally {
                app.files.discard()
            }
            app.media.deleteUnused(repository.snapshot().files.toSet())
            app.settings.update { it.copy(lastPeople = emptySet()) }
            say("글 ${backup.data.letters.size}편을 되살렸어요")
        }
    }

    override fun cancelRestore() {
        // 확인을 눌러 닫힌 창도 이것을 부른다. 되살리는 중이면 풀어 둔 파일을 지우지 않는다.
        if (restoreRequest.value == null) return
        restoreRequest.value = null
        app.scope.launch { app.lock.withLock { app.files.discard() } }
    }

    override fun clearAll() {
        player.stop()
        write("지우지 못했어요") {
            repository.replaceAll(JournalData())
            app.media.deleteUnused(emptySet())
            app.settings.update { it.copy(lastPeople = emptySet()) }
            photos.clear()
            say("글과 사진, 목소리를 모두 지웠어요")
        }
    }

    override fun updateSettings(change: (Settings) -> Settings) {
        app.settings.update(change)
        work("알림을 바꾸지 못했어요") { io { app.syncOutside() } }
    }

    override fun notify(text: String) { noticeChannel.trySend(Notice(text)) }

    override fun onCleared() {
        // 화면을 완전히 닫을 때 녹음하고 있었으면 파일만 끝맺어 둔다. 다음에 열 때 글에 붙는다.
        if (recording.value != null) endRecording()
        player.stop()
    }

    companion object {
        private const val TAG = "Journal"

        /** 책에 담을 글. 오래된 것부터. */
        fun bookEntries(journal: Journal, personId: Long, withSealed: Boolean): List<Entry> =
            (if (withSealed) journal.entries else journal.open).filter { e -> personId == 0L || e.to.any { it.id == personId } }.sortedWith(compareBy({ it.letter.date }, { it.id }))
    }
}
