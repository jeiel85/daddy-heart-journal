package com.jeiel.daddyheartjournal.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.ui.components.Card
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Choice
import com.jeiel.daddyheartjournal.ui.components.PrimaryButton
import com.jeiel.daddyheartjournal.ui.components.SecondaryButton
import com.jeiel.daddyheartjournal.ui.components.SectionTitle
import com.jeiel.daddyheartjournal.ui.components.Toggle
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.viewmodel.JournalViewModel

/** 여러 글을 한 권으로 묶어 앱 밖으로 내보낸다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookScreen(journal: Journal, go: Navigator, onZip: (Long, Boolean) -> Unit, onPdf: (Long, Boolean) -> Unit) {
    var personId by rememberSaveable { mutableLongStateOf(0) }
    var withSealed by rememberSaveable { mutableStateOf(false) }
    val soft = LocalInk.current.soft
    val entries = JournalViewModel.bookEntries(journal, personId, withSealed)
    val sealed = JournalViewModel.bookEntries(journal, personId, true).count { it.letter.isSealed }
    Column(Modifier.fillMaxSize()) {
        TopBar("한 권으로 묶기", go::back)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                SectionTitle("누구에게 쓴 글")
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("모두", personId == 0L, { personId = 0 })
                    journal.people.forEach { p -> Choice(p.name, personId == p.id, { personId = p.id }) }
                }
                if (sealed > 0) Card(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) { Toggle("봉한 편지도 넣기", "${sealed}통이 있어요. 넣으면 책을 받은 사람이 바로 읽을 수 있어요", withSealed, Modifier.padding(horizontal = 16.dp)) { withSealed = it } }
                Text(
                    if (entries.isEmpty()) "묶을 글이 없어요" else "글 ${entries.size}편" + entries.sumOf { it.voiceMillis }.let { if (it > 0) ", 목소리 ${Journal.length(it)}" else "" } + entries.sumOf { it.pictures.size }.let { if (it > 0) ", 사진 ${it}장" else "" },
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp), style = MaterialTheme.typography.titleMedium,
                )
                if (entries.isNotEmpty()) Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("웹 문서로 저장", { onZip(personId, withSealed) }, Modifier.fillMaxWidth())
                    Text("압축 파일 하나에 글과 사진, 목소리가 모두 들어 있어요. 컴퓨터에서 압축을 풀고 '열어 보기.html'을 열면 인터넷 없이도 읽고 들을 수 있어요.", style = MaterialTheme.typography.bodySmall, color = soft)
                    SecondaryButton("PDF로 저장", { onPdf(personId, withSealed) }, Modifier.fillMaxWidth().padding(top = 12.dp))
                    Text("A5 크기 책 모양이라 인쇄소에 맡기거나 집에서 뽑기 좋아요. 목소리는 들어가지 않아요.", style = MaterialTheme.typography.bodySmall, color = soft)
                    Text("저장한 파일에는 암호가 걸려 있지 않아요. 이 앱으로 다시 불러오려면 더보기의 백업을 쓰세요.", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = soft)
                }
            }
        }
    }
}
