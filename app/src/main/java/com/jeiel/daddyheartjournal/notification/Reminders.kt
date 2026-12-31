package com.jeiel.daddyheartjournal.notification

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.jeiel.daddyheartjournal.JournalApp
import com.jeiel.daddyheartjournal.MainActivity
import com.jeiel.daddyheartjournal.R
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Settings
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Journal
import kotlinx.coroutines.launch

data class ReminderText(val title: String, val body: String)

/** 알람 번호는 글 id × 10 + 1(봉한 편지를 열 날), 사람 id × 10 + 2(생일 일주일 전), 그리고 3(매주). */
object Reminders {
    const val WEEKLY = 3
    private const val CHANNEL_ID = "letters"
    private const val EXTRA_CODE = "code"
    private const val HOUR = 3_600_000L
    private const val OPEN_TIME = "09:00"
    private const val EVENING = "20:30"
    const val BIRTHDAY_AHEAD = 7

    fun openCode(letterId: Long): Int = letterId.toInt() * 10 + 1
    fun birthdayCode(personId: Long): Int = personId.toInt() * 10 + 2

    /** 알릴 것이 하나라도 있는지. 있을 때만 알림을 허락받는다. */
    fun needed(data: JournalData, settings: Settings): Boolean =
        data.letters.any { it.isSealed } || (settings.birthdayRemind && data.people.any { it.birthday.isNotEmpty() }) || settings.weekly >= 0

    /** 지금 기록과 설정대로라면 다음에 울려야 할 알람(번호 → 시각). */
    fun plan(data: JournalData, settings: Settings, now: Long): Map<Int, Long> = buildMap {
        val today = Days.ofMillis(now)
        data.letters.filter { it.isSealed }.forEach { letter ->
            Days.at(letter.sealedUntil, OPEN_TIME).takeIf { it > now }?.let { put(openCode(letter.id), it) }
        }
        if (settings.birthdayRemind) data.people.forEach { person ->
            // 이번 생일의 일주일 전이 지났으면 다음 해 것을 잡는다.
            generateSequence(Journal.nextBirthday(person, today)) { Journal.nextBirthday(person, Days.plus(it, 1)) }
                .map { Days.at(Days.plus(it, -BIRTHDAY_AHEAD), EVENING) }.firstOrNull { it > now }?.let { put(birthdayCode(person.id), it) }
        }
        if (settings.weekly in 0..6) (0..7).map { Days.plus(today, it) }.first { Days.weekdayIndex(it) == settings.weekly && Days.at(it, EVENING) > now }.let { put(WEEKLY, Days.at(it, EVENING)) }
    }

    /** 예약된 알람을 기록에 맞춘다. */
    @Synchronized
    fun sync(context: Context, data: JournalData, settings: Settings, now: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        val before = prefs.all.mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to (value as Long) } }.toMap()
        val plan = plan(data, settings, now)
        // 비정확 알람은 정한 시각보다 늦게 올 수 있다. 시각이 막 지난 알람은 울릴 때까지 잠시 그대로 둔다.
        val waiting = before.filter { (_, at) -> at <= now && now - at < HOUR }
        (before.keys - plan.keys - waiting.keys).forEach { cancel(context, it) }
        val next = plan - waiting.keys
        next.forEach { (code, at) -> schedule(context, code, at) }
        prefs.edit { clear(); (next + waiting).forEach { (code, at) -> putLong(code.toString(), at) } }
    }

    fun forget(context: Context, code: Int) = context.getSharedPreferences("alarms", Context.MODE_PRIVATE).edit { remove(code.toString()) }

    private fun pending(context: Context, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_CODE, code), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(context: Context, code: Int, at: Long) =
        // 정확한 알람 권한이 필요 없는 비정확 알람이다. 정한 시각 전후로 울린다.
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, code))

    private fun cancel(context: Context, code: Int) {
        val intent = pending(context, code)
        context.getSystemService(AlarmManager::class.java).cancel(intent)
        intent.cancel()
    }

    /** 울릴 때 기록을 다시 읽어 글을 만든다. 그사이 뜯었거나, 지웠거나, 껐으면 null. 편지의 제목은 적지 않는다. */
    fun text(code: Int, data: JournalData, settings: Settings, today: String): ReminderText? {
        val journal = Journal(data, today)
        val id = (code / 10).toLong()
        return when {
            code == WEEKLY -> if (settings.weekly < 0) null else ReminderText("이번 주 이야기를 남겨 볼까요?", "한 줄만 적거나 말로 남겨도 돼요")
            code % 10 == 1 -> journal.arrived.firstOrNull { it.id == id }?.let { ReminderText("오늘 열 수 있는 편지가 있어요", if (it.to.isEmpty()) "봉해 둔 편지예요" else "${it.names}에게 쓴 편지예요") }
            code % 10 == 2 -> if (!settings.birthdayRemind) null else journal.birthdays(BIRTHDAY_AHEAD).firstOrNull { it.person.id == id && it.days > 0 }
                ?.let { ReminderText("${it.person.name} 생일이 ${it.days}일 남았어요", "${it.turning}살 생일에 줄 편지를 써 보세요") }
            else -> null
        }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "편지와 생일 알림", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "봉한 편지를 열 날과 다가오는 생일을 알려 줍니다"
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, code: Int, text: ReminderText) {
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, code, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(text.title).setContentText(text.body).setContentIntent(open).setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(context, CHANNEL_ID).setSmallIcon(R.drawable.ic_notification).setContentTitle("알림이 있어요").build())
            .build()
        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) manager.notify(code, notification) else Log.i("Reminders", "알림이 꺼져 있어 $code 를 보이지 않음")
    }

    fun codeOf(intent: Intent): Int = intent.getIntExtra(EXTRA_CODE, 0)
}

/** 브로드캐스트가 끝나기 전에 일을 마친다. */
private fun BroadcastReceiver.work(context: Context, block: suspend (JournalApp) -> Unit) {
    val app = context.applicationContext as JournalApp
    val pending = goAsync()
    app.scope.launch {
        try {
            block(app)
        } catch (e: Exception) {
            // 수신기에는 보여 줄 화면이 없다. 다음에 앱을 열면 다시 맞춘다.
            Log.e("Reminders", "알림을 처리하지 못함", e)
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        val code = Reminders.codeOf(intent)
        Reminders.text(code, app.repository.snapshot(), app.settings.settings.value, Days.today())?.let { Reminders.show(app, code, it) }
        Reminders.forget(app, code)
        app.syncOutside()
    }
}

/** 재부팅과 앱 업데이트로 사라진 알람을 다시 예약한다. */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        work(context) { it.syncOutside() }
    }
}
