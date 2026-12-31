package com.jeiel.daddyheartjournal

import android.app.Application
import com.jeiel.daddyheartjournal.data.AppDatabase
import com.jeiel.daddyheartjournal.data.JournalFiles
import com.jeiel.daddyheartjournal.data.JournalRepository
import com.jeiel.daddyheartjournal.data.MediaFiles
import com.jeiel.daddyheartjournal.data.SettingsStore
import com.jeiel.daddyheartjournal.notification.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import java.io.File

class JournalApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository by lazy { JournalRepository(AppDatabase.get(this)) }
    val settings by lazy { SettingsStore.get(this) }
    val media by lazy { MediaFiles(File(filesDir, "media")) }
    val files by lazy { JournalFiles(this, media) }

    /** 녹음하는 동안 쓰는 자리. 여기 남아 있는 파일은 앱이 죽어 끝맺지 못한 녹음이다. */
    val recordingFolder by lazy { File(filesDir, "recording") }

    /** 기록을 바꾸는 일은 부탁한 차례대로 하나씩 한다. 쓰던 글이 옛 내용으로 되돌아가거나 파일이 서로 지워지지 않게 한다. */
    val lock = Mutex()

    /** 기록이 바뀐 뒤 부른다. */
    suspend fun changed() {
        settings.update { it.copy(lastChangeAt = System.currentTimeMillis()) }
        syncOutside()
    }

    /** 예약해 둔 알림을 기록에 맞춘다. */
    suspend fun syncOutside() = Reminders.sync(this, repository.snapshot(), settings.settings.value)
}
