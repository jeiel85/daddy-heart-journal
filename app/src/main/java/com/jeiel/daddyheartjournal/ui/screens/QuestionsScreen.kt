package com.jeiel.daddyheartjournal.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.domain.Questions
import com.jeiel.daddyheartjournal.ui.components.AppIcons
import com.jeiel.daddyheartjournal.ui.components.Card
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Empty
import com.jeiel.daddyheartjournal.ui.components.Envelope
import com.jeiel.daddyheartjournal.ui.components.Wax
import com.jeiel.daddyheartjournal.ui.components.Line
import com.jeiel.daddyheartjournal.ui.components.SectionTitle
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.ui.theme.Serif
import com.jeiel.daddyheartjournal.viewmodel.JournalActions

@Composable
fun QuestionsScreen(journal: Journal, actions: JournalActions, go: Navigator) = Column(Modifier.fillMaxSize()) {
    val ink = LocalInk.current
    TopBar("질문")
    Centered(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                val answered = Questions.groups.sumOf { g -> g.questions.count { journal.answer(it) != null } }
                Text(if (answered == 0) "누르면 그 질문에 답하는 글을 시작해요" else "${Questions.count}개 가운데 ${answered}개에 답했어요", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium, color = ink.soft)
            }
            items(Questions.groups, { it.title }) { group ->
                SectionTitle(group.title, trailing = "${group.questions.count { journal.answer(it) != null }}/${group.questions.size}")
                Card(Modifier.padding(horizontal = 16.dp)) {
                    group.questions.forEachIndexed { i, question ->
                        if (i > 0) Line(Modifier.padding(start = 16.dp))
                        val answer = journal.answer(question)
                        Row(
                            Modifier.fillMaxWidth().clickable { if (answer != null) go.letter(answer.id) else actions.newLetter(question, null) { go.write(it) } }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(question, style = MaterialTheme.typography.bodyLarge, color = if (answer != null) ink.soft else ink.ink)
                                if (answer != null) Text("${Days.dotted(answer.letter.date)}에 답했어요", style = MaterialTheme.typography.bodySmall, color = ink.soft)
                            }
                            Icon(if (answer != null) AppIcons.Check else AppIcons.Edit, null, Modifier.size(20.dp), tint = ink.soft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SealedScreen(journal: Journal, go: Navigator) = Column(Modifier.fillMaxSize()) {
    TopBar("봉한 편지")
    Centered(Modifier.weight(1f)) {
        if (journal.sealed.isEmpty()) Empty("봉한 편지가 없어요", "글을 쓰고 '봉하기'를 누르면 정한 날까지 봉투로 보관해요. 일곱 살 생일이나 스무 살 생일에 맞춰 둘 수 있어요.") { Envelope(Modifier.padding(top = 20.dp).size(200.dp, 129.dp)) }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            listOf("이제 열 수 있어요" to journal.arrived, "기다리는 편지" to journal.waiting).filter { it.second.isNotEmpty() }.forEach { (title, list) ->
                item(title) {
                    SectionTitle(title, trailing = "${list.size}통")
                    Card(Modifier.padding(horizontal = 16.dp)) {
                        list.forEachIndexed { i, e ->
                            if (i > 0) Line(Modifier.padding(start = 68.dp))
                            Row(Modifier.fillMaxWidth().clickable { go.letter(e.id) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Wax(38.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(if (e.to.isEmpty()) "받을 사람을 적지 않음" else "${e.names}에게", style = MaterialTheme.typography.titleMedium.copy(fontFamily = Serif))
                                    Text(Days.long(e.letter.sealedUntil), style = MaterialTheme.typography.bodyMedium)
                                    val age = e.to.singleOrNull()?.let { p -> Journal.age(p, e.letter.sealedUntil).takeIf { it.isNotEmpty() && e.letter.sealedUntil > p.birthday } }
                                    Text(listOfNotNull(age?.let { "그날 $it" }, "${Days.dotted(e.letter.date)}에 씀").joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                                }
                                Icon(AppIcons.Forward, null, tint = LocalInk.current.soft)
                            }
                        }
                    }
                }
            }
        }
    }
}
