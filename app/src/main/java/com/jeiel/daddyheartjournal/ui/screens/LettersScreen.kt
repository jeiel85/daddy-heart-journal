package com.jeiel.daddyheartjournal.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Entry
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.ui.components.AirmailEdge
import com.jeiel.daddyheartjournal.ui.components.AppIcons
import com.jeiel.daddyheartjournal.ui.components.Card
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Choice
import com.jeiel.daddyheartjournal.ui.components.Empty
import com.jeiel.daddyheartjournal.ui.components.Envelope
import com.jeiel.daddyheartjournal.ui.components.Line
import com.jeiel.daddyheartjournal.ui.components.LineField
import com.jeiel.daddyheartjournal.ui.components.PrimaryButton
import com.jeiel.daddyheartjournal.ui.components.SecondaryButton
import com.jeiel.daddyheartjournal.ui.components.SectionTitle
import com.jeiel.daddyheartjournal.ui.components.Thumb
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.components.Wax
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.ui.theme.Serif
import com.jeiel.daddyheartjournal.viewmodel.JournalActions

@Composable
fun LettersScreen(journal: Journal, actions: JournalActions, go: Navigator, lockMissing: Boolean, startSearching: Boolean = false) {
    var searching by rememberSaveable { mutableStateOf(startSearching) }
    var query by rememberSaveable { mutableStateOf("") }
    var personId by rememberSaveable { mutableLongStateOf(0) }
    val person = journal.person(personId)
    val found = remember(journal, query, person) { journal.find(query, person?.id ?: 0) }
    BackHandler(searching) { searching = false; query = "" }
    fun new(question: String = "", people: Set<Long>? = person?.let { setOf(it.id) }, record: Boolean = false) = actions.newLetter(question, people) { go.write(it, record) }

    Column(Modifier.fillMaxSize()) {
        TopBar("아빠의 기록장") {
            if (journal.open.isNotEmpty()) IconButton({ searching = !searching; query = "" }) { Icon(if (searching) AppIcons.Close else AppIcons.Search, if (searching) "찾기 닫기" else "찾기") }
        }
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (searching) item { LineField(query, { query = it }, "글, 꼬리표, 이름에서 찾기", Modifier.padding(horizontal = 16.dp)) }
                if (lockMissing) item { Hint("휴대폰의 화면 잠금이 꺼져 있어 앱도 잠기지 않아요", "휴대폰 설정에서 화면 잠금을 다시 켜 주세요") }
                if (!searching) {
                    items(journal.arrived, { "arrived${it.id}" }) { ArrivedCard(it) { go.letter(it.id) } }
                    items(journal.birthdays(30), { "birthday${it.person.id}" }) { b ->
                        Hint(
                            if (b.days == 0) "오늘은 ${b.person.name} 생일이에요" else "${b.person.name} 생일이 ${b.days}일 남았어요", "${b.turning}살 생일 편지 쓰기",
                            onClick = { new(people = setOf(b.person.id)) },
                        )
                    }
                    items(journal.onThisDay, { "day${it.id}" }) { e -> Hint("${journal.today.take(4).toInt() - e.letter.date.take(4).toInt()}년 전 오늘", e.headline) { go.letter(e.id) } }
                }
                if (journal.people.size > 1 && journal.open.isNotEmpty()) item {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("모두", person == null, { personId = 0 })
                        journal.people.forEach { p -> Choice(p.name, person?.id == p.id, { personId = p.id }) }
                    }
                }
                if (journal.open.isEmpty()) item { FirstRun(journal, go) }
                else if (found.isEmpty()) item {
                    if (query.isBlank()) Empty("${person?.name}에게 쓴 글이 아직 없어요", "아래 단추로 첫 글을 남겨 보세요")
                    else Empty("찾는 글이 없어요", if (journal.sealed.isEmpty()) "다른 낱말로 찾아 보세요" else "봉한 편지의 내용은 찾기에 나오지 않아요")
                }
                found.groupBy { it.letter.date.take(7) }.forEach { (month, list) ->
                    item(month) { SectionTitle("${month.take(4)}년 ${month.drop(5).toInt()}월", trailing = "${list.size}편") }
                    item("list$month") {
                        Card(Modifier.padding(horizontal = 16.dp)) { list.forEachIndexed { i, e -> if (i > 0) Line(Modifier.padding(start = 72.dp)); EntryRow(e) { go.letter(e.id) } } }
                    }
                }
            }
        }
        // 무엇보다 자주 누르는 두 단추라 늘 같은 자리에 둔다.
        Centered { WriteButtons({ new() }, { new(record = true) }) }
    }
}

@Composable
fun WriteButtons(onWrite: () -> Unit, onSpeak: () -> Unit) = Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    SecondaryButton("말로 남기기", onSpeak, Modifier.weight(1.3f), AppIcons.Mic)
    PrimaryButton("글 쓰기", onWrite, Modifier.weight(1f))
}

@Composable
private fun FirstRun(journal: Journal, go: Navigator) = Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Envelope(Modifier.width(220.dp).padding(bottom = 12.dp))
    if (journal.people.isEmpty()) {
        Text("누구에게 남길까요?", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text("받을 사람을 적어 두면 쓴 날의 나이가 글에 함께 남고, 생일에 맞춰 봉해 둘 수 있어요.", style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft, textAlign = TextAlign.Center)
        SecondaryButton("받을 사람 적기", { go.person() }, Modifier.padding(top = 8.dp))
    } else {
        Text("첫 글을 남겨 보세요", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text("쓰는 대로 바로 저장돼요. 적기 번거로우면 말로 남겨도 되고, 무엇을 쓸지 떠오르지 않으면 질문을 골라 보세요.", style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft, textAlign = TextAlign.Center)
        SecondaryButton("질문 고르기", { go.tab(Tab.QUESTIONS) }, Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun ArrivedCard(e: Entry, onClick: () -> Unit) = Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clickable(onClick = onClick)) {
    AirmailEdge()
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Wax(40.dp)
        Column(Modifier.weight(1f)) {
            Text("오늘 열 수 있는 편지", style = MaterialTheme.typography.titleMedium)
            Text("${Days.dotted(e.letter.date)}에 " + (if (e.to.isEmpty()) "" else "${e.names}에게 ") + "쓰고 봉했어요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
        }
        Icon(AppIcons.Forward, null, tint = LocalInk.current.soft)
    }
}

@Composable
private fun Hint(title: String, body: String, onClick: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (onClick != null) Icon(AppIcons.Forward, null, tint = LocalInk.current.soft)
}

@Composable
fun EntryRow(e: Entry, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.widthIn(min = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${e.letter.date.takeLast(2).toInt()}", style = MaterialTheme.typography.titleLarge)
            Text("${Days.weekday(e.letter.date)}요일", style = MaterialTheme.typography.bodySmall, color = ink.soft)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(e.headline, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Serif), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (e.snippet.isNotEmpty()) Text(e.snippet, style = MaterialTheme.typography.bodyMedium, color = ink.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val about = listOfNotNull(
                e.names.takeIf { it.isNotEmpty() }?.let { "${it}에게" }, if (e.voices.isNotEmpty()) "목소리 ${Journal.length(e.voiceMillis)}" else null,
                if (e.pictures.isNotEmpty()) "사진 ${e.pictures.size}장" else null,
            ).joinToString(" · ")
            if (about.isNotEmpty()) Text(about, style = MaterialTheme.typography.bodySmall, color = ink.soft)
        }
        e.pictures.firstOrNull()?.let { Thumb(it.file, null, Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))) }
    }
}
