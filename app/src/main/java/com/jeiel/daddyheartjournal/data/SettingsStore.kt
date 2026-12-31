package com.jeiel.daddyheartjournal.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** 휴대폰의 화면 잠금으로 앱을 잠근다. */
    val appLock: Boolean = false,
    /** 생일 일주일 전에 알린다. */
    val birthdayRemind: Boolean = true,
    /** 매주 쓰라고 알릴 요일. 일요일이 0이고, 알리지 않으면 -1. */
    val weekly: Int = -1,
    /** 지난번에 고른 사람. 새 글을 쓸 때 미리 골라 둔다. */
    val lastPeople: Set<Long> = emptySet(),
    val lastBackupAt: Long = 0,
    val lastChangeAt: Long = 0,
) {
    val needsBackup: Boolean get() = lastChangeAt > lastBackupAt
}

class SettingsStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val flow = MutableStateFlow(read())
    val settings: StateFlow<Settings> get() = flow

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(flow.value)
        prefs.edit {
            putString("theme", next.theme.name)
            putBoolean("appLock", next.appLock)
            putBoolean("birthdayRemind", next.birthdayRemind)
            putInt("weekly", next.weekly)
            putString("lastPeople", next.lastPeople.joinToString(","))
            putLong("lastBackupAt", next.lastBackupAt)
            putLong("lastChangeAt", next.lastChangeAt)
        }
        flow.value = next
    }

    private fun read() = Settings(
        theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM,
        appLock = prefs.getBoolean("appLock", false),
        birthdayRemind = prefs.getBoolean("birthdayRemind", true),
        weekly = prefs.getInt("weekly", -1),
        lastPeople = prefs.getString("lastPeople", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toSet(),
        lastBackupAt = prefs.getLong("lastBackupAt", 0),
        lastChangeAt = prefs.getLong("lastChangeAt", 0),
    )

    companion object {
        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore = instance ?: synchronized(this) { instance ?: SettingsStore(context.applicationContext).also { instance = it } }
    }
}
