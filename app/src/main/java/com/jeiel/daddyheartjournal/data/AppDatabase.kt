package com.jeiel.daddyheartjournal.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// 1.0은 패키지 이름이 달라 이 앱과 자료를 나누지 않는다. 그래서 1부터 새로 센다.
@Database(entities = [Person::class, Letter::class, Address::class, Voice::class, Picture::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): JournalDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        // 업그레이드 경로가 빠지면 기록을 비우는 대신 여는 데 실패해야 한다. 그래서 fallbackToDestructiveMigration을 쓰지 않는다.
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "journal").build().also { instance = it }
        }
    }
}
