package com.jeiel.daddyheartjournal.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.domain.DateInput
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.ui.components.AppIcons
import com.jeiel.daddyheartjournal.ui.components.Card
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Choices
import com.jeiel.daddyheartjournal.ui.components.Confirm
import com.jeiel.daddyheartjournal.ui.components.DateField
import com.jeiel.daddyheartjournal.ui.components.Empty
import com.jeiel.daddyheartjournal.ui.components.Line
import com.jeiel.daddyheartjournal.ui.components.LineField
import com.jeiel.daddyheartjournal.ui.components.PrimaryButton
import com.jeiel.daddyheartjournal.ui.components.SecondaryButton
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.viewmodel.JournalActions

private val RELATIONS = listOf("아들", "딸", "아내", "부모님", "나")

@Composable
fun PeopleScreen(journal: Journal, go: Navigator) = Column(Modifier.fillMaxSize()) {
    TopBar("받는 사람", go::back)
    Centered(Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (journal.people.isEmpty()) Empty("아직 적은 사람이 없어요", "아이나 아내처럼 글을 남기고 싶은 사람을 적어 주세요")
            else Card(Modifier.padding(horizontal = 16.dp)) {
                journal.people.forEachIndexed { i, p ->
                    if (i > 0) Line()
                    Row(Modifier.fillMaxWidth().clickable { go.person(p.id) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            val open = journal.open.count { e -> e.to.any { it.id == p.id } }
                            val sealed = journal.sealed.count { e -> e.to.any { it.id == p.id } }
                            Text(
                                listOfNotNull(p.relation.ifEmpty { null }, Journal.age(p, journal.today).ifEmpty { null }, "글 ${open}편" + if (sealed > 0) ", 봉한 편지 ${sealed}통" else "").joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft,
                            )
                        }
                        Icon(AppIcons.Forward, null, tint = LocalInk.current.soft)
                    }
                }
            }
        }
    }
    Centered { SecondaryButton("사람 더하기", { go.person() }, Modifier.fillMaxWidth().padding(16.dp), AppIcons.Plus) }
}

@Composable
fun PersonScreen(journal: Journal, actions: JournalActions, go: Navigator, id: Long, letterId: Long) {
    val old = journal.person(id)
    if (id != 0L && old == null) return
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var relation by rememberSaveable { mutableStateOf(old?.relation.orEmpty()) }
    var birthday by rememberSaveable { mutableStateOf(old?.birthday?.takeIf { it.isNotEmpty() }?.let(Days::dotted).orEmpty()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val date = DateInput.parseLoose(birthday, journal.today)
    fun save() {
        tried = true
        if (name.isBlank() || (birthday.isNotBlank() && date == null)) return
        actions.savePerson(Person(id, name.trim(), relation.trim(), date.orEmpty())) { saved ->
            // 글을 쓰다가 더했으면 그 글의 받는 사람으로 고른다.
            if (letterId != 0L) actions.setPeople(letterId, journal.entry(letterId)?.to.orEmpty().map { it.id }.toSet() + saved)
            go.back()
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(if (old == null) "받을 사람" else "받는 사람 고치기", go::back, close = true) { if (old != null) IconButton({ deleting = true }) { Icon(AppIcons.Trash, "지우기") } }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LineField(name, { name = it }, "이름이나 부르는 말", placeholder = "예: 민준, 여보", error = if (tried && name.isBlank()) "이름을 적어 주세요" else "", textStyle = MaterialTheme.typography.titleLarge)
                LineField(relation, { relation = it }, "사이 (없어도 돼요)", placeholder = "예: 첫째 딸")
                Choices(RELATIONS, relation, { relation = it }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                DateField(birthday, { birthday = it }, journal.today, label = "생일 (없어도 돼요)", optional = true)
                Text("생일을 적으면 글에 그날의 나이가 함께 남고, 생일 일주일 전에 편지를 쓰라고 알려 드려요.", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
            }
        }
        Centered { PrimaryButton("저장", ::save, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) }
    }
    if (deleting && old != null) Confirm("${old.name}을(를) 지울까요?", "이 사람에게 쓴 글은 남고, 받는 사람에서만 빠져요.", "지우기", { actions.deletePerson(old); go.back() }) { deleting = false }
}
