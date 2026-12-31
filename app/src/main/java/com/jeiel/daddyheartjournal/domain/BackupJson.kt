package com.jeiel.daddyheartjournal.domain

import com.jeiel.daddyheartjournal.data.Address
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.Picture
import com.jeiel.daddyheartjournal.data.Voice
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupFormatException(message: String) : Exception(message)

/** 백업 파일 안의 기록. 읽을 때 앞뒤가 맞는지 확인해, 깨진 파일로 기록을 덮어쓰지 않게 한다. */
object BackupJson {
    private const val APP = "daddyheartjournal"
    private const val VERSION = 1
    private val PICTURE = Regex("""[A-Za-z0-9_\-]{1,120}\.jpg""")
    private val VOICE = Regex("""[A-Za-z0-9_\-]{1,120}\.m4a""")

    fun write(data: JournalData, exportedAt: Long): String = JSONObject()
        .put("app", APP).put("version", VERSION).put("exportedAt", exportedAt)
        .put("people", data.people.toJson { put("id", it.id).put("name", it.name).put("relation", it.relation).put("birthday", it.birthday) })
        .put("letters", data.letters.toJson {
            put("id", it.id).put("title", it.title).put("body", it.body).put("date", it.date).put("tags", it.tags).put("question", it.question)
                .put("sealedUntil", it.sealedUntil).put("openedOn", it.openedOn).put("updatedAt", it.updatedAt)
        })
        .put("addresses", data.addresses.toJson { put("letterId", it.letterId).put("personId", it.personId) })
        .put("voices", data.voices.toJson { put("id", it.id).put("letterId", it.letterId).put("file", it.file).put("millis", it.millis).put("levels", it.levels) })
        .put("pictures", data.pictures.toJson { put("id", it.id).put("letterId", it.letterId).put("file", it.file) })
        .toString()

    fun read(text: String): JournalData = try {
        val root = JSONObject(text)
        if (root.optString("app") != APP) throw BackupFormatException("이 앱에서 만든 백업 파일이 아니에요")
        if (root.getInt("version") > VERSION) throw BackupFormatException("더 새로운 버전에서 만든 백업이에요. 앱을 업데이트해 주세요")
        JournalData(
            root.getJSONArray("people").map { Person(it.getLong("id"), it.getString("name"), it.getString("relation"), it.getString("birthday")) },
            root.getJSONArray("letters").map {
                Letter(
                    it.getLong("id"), it.getString("title"), it.getString("body"), it.getString("date"), it.getString("tags"), it.getString("question"),
                    it.getString("sealedUntil"), it.getString("openedOn"), it.getLong("updatedAt"),
                )
            },
            root.getJSONArray("addresses").map { Address(it.getLong("letterId"), it.getLong("personId")) },
            root.getJSONArray("voices").map { Voice(it.getLong("id"), it.getLong("letterId"), it.getString("file"), it.getLong("millis"), it.getString("levels")) },
            root.getJSONArray("pictures").map { Picture(it.getLong("id"), it.getLong("letterId"), it.getString("file")) },
        ).also(::check)
    } catch (e: JSONException) {
        throw BackupFormatException("백업 파일이 깨졌거나 다른 파일이에요")
    } catch (e: IllegalArgumentException) {
        throw BackupFormatException("백업 파일의 내용이 올바르지 않아요")
    }

    private fun check(data: JournalData) {
        fun distinct(keys: List<Any>) = require(keys.toSet().size == keys.size)
        fun blankOrDate(date: String) = date.isEmpty() || DateInput.isValid(date)
        distinct(data.people.map { it.id }); distinct(data.letters.map { it.id }); distinct(data.addresses)
        distinct(data.voices.map { it.id }); distinct(data.pictures.map { it.id }); distinct(data.files)
        val people = data.people.map { it.id }.toSet()
        val letters = data.letters.map { it.id }.toSet()
        require(data.people.all { it.id > 0 && it.name.isNotBlank() && blankOrDate(it.birthday) })
        require(data.letters.all { it.id > 0 && DateInput.isValid(it.date) && blankOrDate(it.sealedUntil) && blankOrDate(it.openedOn) })
        require(data.addresses.all { it.letterId in letters && it.personId in people })
        // 파일 이름에 경로가 섞이면 보관 폴더 밖에 쓰게 된다.
        require(data.voices.all { it.id > 0 && it.letterId in letters && VOICE.matches(it.file) && it.millis >= 0 && it.levels.all { c -> c in '0'..'9' } })
        require(data.pictures.all { it.id > 0 && it.letterId in letters && PICTURE.matches(it.file) })
    }

    private fun <T> List<T>.toJson(fill: JSONObject.(T) -> JSONObject): JSONArray = JSONArray().also { array -> forEach { array.put(JSONObject().fill(it)) } }
    private fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = List(length()) { read(getJSONObject(it)) }
}
