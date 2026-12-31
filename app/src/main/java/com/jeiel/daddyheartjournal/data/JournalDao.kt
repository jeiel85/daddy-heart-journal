package com.jeiel.daddyheartjournal.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalDao {
    @Query("SELECT * FROM people ORDER BY id") fun people(): Flow<List<Person>>
    @Query("SELECT * FROM letters ORDER BY date DESC, id DESC") fun letters(): Flow<List<Letter>>
    @Query("SELECT * FROM letter_people ORDER BY letterId, personId") fun addresses(): Flow<List<Address>>
    @Query("SELECT * FROM voices ORDER BY id") fun voices(): Flow<List<Voice>>
    @Query("SELECT * FROM pictures ORDER BY id") fun pictures(): Flow<List<Picture>>

    @Query("SELECT * FROM people ORDER BY id") suspend fun peopleOnce(): List<Person>
    @Query("SELECT * FROM letters ORDER BY date DESC, id DESC") suspend fun lettersOnce(): List<Letter>
    @Query("SELECT * FROM letter_people ORDER BY letterId, personId") suspend fun addressesOnce(): List<Address>
    @Query("SELECT * FROM voices ORDER BY id") suspend fun voicesOnce(): List<Voice>
    @Query("SELECT * FROM pictures ORDER BY id") suspend fun picturesOnce(): List<Picture>

    @Insert suspend fun insert(person: Person): Long
    @Update suspend fun update(person: Person)
    @Delete suspend fun delete(person: Person)
    @Insert suspend fun insertPeople(people: List<Person>)

    @Insert suspend fun insert(letter: Letter): Long
    @Insert suspend fun insertLetters(letters: List<Letter>)
    @Query("DELETE FROM letters WHERE id = :id") suspend fun deleteLetter(id: Long)

    // 글은 쓰는 동안 계속 저장한다. 다른 칸을 옛 값으로 덮지 않게 바뀐 칸만 고친다.
    @Query("UPDATE letters SET title = :title, body = :body, updatedAt = :now WHERE id = :id") suspend fun setText(id: Long, title: String, body: String, now: Long)
    @Query("UPDATE letters SET date = :date, updatedAt = :now WHERE id = :id") suspend fun setDate(id: Long, date: String, now: Long)
    @Query("UPDATE letters SET tags = :tags, updatedAt = :now WHERE id = :id") suspend fun setTags(id: Long, tags: String, now: Long)
    @Query("UPDATE letters SET question = :question WHERE id = :id") suspend fun setQuestion(id: Long, question: String)
    @Query("UPDATE letters SET sealedUntil = :until, openedOn = :opened WHERE id = :id") suspend fun setSeal(id: Long, until: String, opened: String)

    @Insert suspend fun insertAddresses(addresses: List<Address>)
    @Query("DELETE FROM letter_people WHERE letterId = :letterId") suspend fun clearAddresses(letterId: Long)

    @Insert suspend fun insert(voice: Voice): Long
    @Insert suspend fun insertVoices(voices: List<Voice>)
    @Delete suspend fun delete(voice: Voice)
    @Insert suspend fun insertPictures(pictures: List<Picture>)
    @Delete suspend fun delete(picture: Picture)

    @Query("DELETE FROM people") suspend fun clearPeople()
    @Query("DELETE FROM letters") suspend fun clearLetters()
}
