package com.jeiel.daddyheartjournal.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map

/** 지운 글과 거기 딸린 것. 되돌릴 때 쓴다. */
data class RemovedLetter(val letter: Letter, val addresses: List<Address>, val voices: List<Voice>, val pictures: List<Picture>) {
    val files: List<String> get() = voices.map { it.file } + pictures.map { it.file }
}

data class RemovedPerson(val person: Person, val addresses: List<Address>)

class JournalRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    /** 무엇이든 바뀌면 다섯 표를 한 번에 다시 읽는다. 표마다 따로 읽어 합치면 서로 맞지 않는 순간이 섞인다. */
    val data: Flow<JournalData> = db.invalidationTracker.createFlow("people", "letters", "letter_people", "voices", "pictures").conflate().map { snapshot() }

    suspend fun snapshot(): JournalData = db.withTransaction { JournalData(dao.peopleOnce(), dao.lettersOnce(), dao.addressesOnce(), dao.voicesOnce(), dao.picturesOnce()) }

    suspend fun savePerson(person: Person): Long = if (person.id == 0L) dao.insert(person) else person.id.also { dao.update(person) }

    suspend fun deletePerson(person: Person): RemovedPerson = db.withTransaction {
        RemovedPerson(person, dao.addressesOnce().filter { it.personId == person.id }).also { dao.delete(person) }
    }

    /** 그사이 지워진 글로 가는 주소는 되돌리지 않는다. */
    suspend fun putBack(removed: RemovedPerson) = db.withTransaction {
        val letters = dao.lettersOnce().map { it.id }.toSet()
        dao.insert(removed.person)
        dao.insertAddresses(removed.addresses.filter { it.letterId in letters })
    }

    suspend fun addLetter(letter: Letter, people: Collection<Long>): Long = db.withTransaction {
        dao.insert(letter).also { id -> dao.insertAddresses(people.map { Address(id, it) }) }
    }

    suspend fun setText(id: Long, title: String, body: String, now: Long) = dao.setText(id, title, body, now)
    suspend fun setDate(id: Long, date: String, now: Long) = dao.setDate(id, date, now)
    suspend fun setTags(id: Long, tags: String, now: Long) = dao.setTags(id, tags, now)
    suspend fun setQuestion(id: Long, question: String) = dao.setQuestion(id, question)
    suspend fun setPeople(id: Long, people: Collection<Long>) = db.withTransaction { dao.clearAddresses(id); dao.insertAddresses(people.map { Address(id, it) }) }

    suspend fun seal(id: Long, until: String) = dao.setSeal(id, until, "")
    suspend fun unseal(id: Long) = dao.setSeal(id, "", "")
    suspend fun open(letter: Letter, today: String) = dao.setSeal(letter.id, letter.sealedUntil, today)

    suspend fun deleteLetter(letter: Letter): RemovedLetter = db.withTransaction {
        val data = snapshot()
        dao.deleteLetter(letter.id)
        RemovedLetter(
            data.letters.firstOrNull { it.id == letter.id } ?: letter, data.addresses.filter { it.letterId == letter.id },
            data.voices.filter { it.letterId == letter.id }, data.pictures.filter { it.letterId == letter.id },
        )
    }

    suspend fun putBack(removed: RemovedLetter) = db.withTransaction {
        val people = dao.peopleOnce().map { it.id }.toSet()
        dao.insert(removed.letter)
        dao.insertAddresses(removed.addresses.filter { it.personId in people })
        dao.insertVoices(removed.voices)
        dao.insertPictures(removed.pictures)
    }

    /** 아무것도 적지 않고 나온 글을 치운다. [id]가 0이면 모두 본다. */
    suspend fun deleteBlank(id: Long = 0) = db.withTransaction {
        val data = snapshot()
        data.letters.filter { (id == 0L || it.id == id) && data.isBlank(it) }.forEach { dao.deleteLetter(it.id) }
    }

    suspend fun addVoice(voice: Voice): Long = dao.insert(voice)
    suspend fun deleteVoice(voice: Voice) = dao.delete(voice)
    suspend fun addPictures(pictures: List<Picture>) = dao.insertPictures(pictures)
    suspend fun deletePicture(picture: Picture) = dao.delete(picture)

    suspend fun replaceAll(data: JournalData) = db.withTransaction {
        dao.clearLetters(); dao.clearPeople()
        dao.insertPeople(data.people); dao.insertLetters(data.letters); dao.insertAddresses(data.addresses)
        dao.insertVoices(data.voices); dao.insertPictures(data.pictures)
    }
}
