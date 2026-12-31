package com.jeiel.daddyheartjournal.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private val repository = JournalRepository(db)

    @After fun close() = db.close()

    /** 표마다 따로 읽으면 사람은 사라졌는데 그 사람에게 쓴 주소가 남은 순간이 화면에 온다. */
    @Test
    fun neverShowsAnAddressWithoutItsPersonOrLetter() = runBlocking {
        val person = Person(1, "민준")
        val full = JournalData(listOf(person), (1L..200L).map { Letter(it, body = "글", date = "2026-01-01") }, (1L..200L).map { Address(it, 1) })
        repository.replaceAll(full)
        val broken = mutableListOf<String>()
        val seen = launch(Dispatchers.Default) {
            repository.data.collect { d ->
                val people = d.people.map { it.id }.toSet(); val letters = d.letters.map { it.id }.toSet()
                if (d.addresses.any { it.personId !in people || it.letterId !in letters }) broken += "사람 ${d.people.size}, 글 ${d.letters.size}, 주소 ${d.addresses.size}"
            }
        }
        repeat(60) {
            val removed = repository.deletePerson(person)
            repository.data.first { it.people.isEmpty() }
            repository.putBack(removed)
            repository.data.first { it.addresses.size == 200 }
        }
        repository.replaceAll(JournalData())
        assertEquals(JournalData(), repository.data.first { it.letters.isEmpty() && it.addresses.isEmpty() && it.people.isEmpty() })
        seen.cancelAndJoin()
        assertEquals(emptyList<String>(), broken)
    }
}
