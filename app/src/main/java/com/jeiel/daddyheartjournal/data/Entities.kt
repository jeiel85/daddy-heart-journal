package com.jeiel.daddyheartjournal.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 글을 받을 사람. */
@Entity(tableName = "people")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** "딸", "아내"처럼 부르는 사이. */
    val relation: String = "",
    /** YYYY-MM-DD. 모르면 비어 있다. */
    val birthday: String = "",
)

@Entity(tableName = "letters")
data class Letter(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val body: String = "",
    val date: String,
    /** 빈칸으로 나눈 꼬리표. */
    val tags: String = "",
    /** 질문을 보고 썼으면 그 질문. */
    val question: String = "",
    /** 봉한 편지를 열기로 한 날. 비어 있으면 봉하지 않았다. */
    val sealedUntil: String = "",
    /** 봉투를 연 날. 그 뒤로는 보통 글처럼 읽는다. */
    val openedOn: String = "",
    val updatedAt: Long = 0,
) {
    val isSealed: Boolean get() = sealedUntil.isNotEmpty() && openedOn.isEmpty()
    val tagList: List<String> get() = tags.split(' ', ',', '#').filter { it.isNotBlank() }
}

/** 누구에게 쓴 글인지. 한 글을 여러 사람에게 남길 수 있다. */
@Entity(
    tableName = "letter_people", primaryKeys = ["letterId", "personId"], indices = [Index("personId")],
    foreignKeys = [
        ForeignKey(entity = Letter::class, parentColumns = ["id"], childColumns = ["letterId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Person::class, parentColumns = ["id"], childColumns = ["personId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class Address(val letterId: Long, val personId: Long)

@Entity(
    tableName = "voices", indices = [Index("letterId")],
    foreignKeys = [ForeignKey(entity = Letter::class, parentColumns = ["id"], childColumns = ["letterId"], onDelete = ForeignKey.CASCADE)],
)
data class Voice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val letterId: Long,
    /** 보관 폴더 안의 파일 이름. */
    val file: String,
    val millis: Long,
    /** 소리 크기를 처음부터 끝까지 0~9로 적은 것. 되찾은 녹음처럼 모르면 비어 있다. */
    val levels: String = "",
)

@Entity(
    tableName = "pictures", indices = [Index("letterId")],
    foreignKeys = [ForeignKey(entity = Letter::class, parentColumns = ["id"], childColumns = ["letterId"], onDelete = ForeignKey.CASCADE)],
)
data class Picture(@PrimaryKey(autoGenerate = true) val id: Long = 0, val letterId: Long, val file: String)

data class JournalData(
    val people: List<Person> = emptyList(),
    val letters: List<Letter> = emptyList(),
    val addresses: List<Address> = emptyList(),
    val voices: List<Voice> = emptyList(),
    val pictures: List<Picture> = emptyList(),
) {
    val files: List<String> get() = voices.map { it.file } + pictures.map { it.file }
    val isEmpty: Boolean get() = people.isEmpty() && letters.isEmpty()

    /** 아무것도 적지 않은 글. */
    fun isBlank(letter: Letter): Boolean =
        letter.title.isBlank() && letter.body.isBlank() && voices.none { it.letterId == letter.id } && pictures.none { it.letterId == letter.id }
}
