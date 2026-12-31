package com.jeiel.daddyheartjournal.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.jeiel.daddyheartjournal.domain.DateInput
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.domain.Seals
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Choice
import com.jeiel.daddyheartjournal.ui.components.DateField
import com.jeiel.daddyheartjournal.ui.components.Envelope
import com.jeiel.daddyheartjournal.ui.components.PrimaryButton
import com.jeiel.daddyheartjournal.ui.components.SectionTitle
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.viewmodel.JournalActions

/** 언제 열지 고르고 봉한다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SealScreen(journal: Journal, actions: JournalActions, go: Navigator, id: Long) {
    val entry = journal.entry(id) ?: return
    var typed by rememberSaveable { mutableStateOf(if (entry.letter.isSealed) Days.dotted(entry.letter.sealedUntil) else "") }
    val date = DateInput.parseAhead(typed, journal.today)
    val ready = date != null && date > journal.today
    Column(Modifier.fillMaxSize()) {
        TopBar("언제 열까요?", go::back, close = true)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                Envelope(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp).width(200.dp))
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Seals.choices(entry.to, journal.today).forEach { c -> Choice(c.label, c.date == date, { typed = Days.dotted(c.date) }) }
                    }
                    if (entry.to.isNotEmpty() && entry.to.all { it.birthday.isEmpty() }) Text("받는 사람의 생일을 적어 두면 '일곱 살 생일'처럼 고를 수 있어요. 더보기의 '받는 사람'에서 적어요.", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                }
                SectionTitle("날짜로 정하기")
                DateField(typed, { typed = it }, journal.today, Modifier.padding(horizontal = 4.dp), label = "여는 날", optional = true, parse = DateInput::parseAhead)
                val body = when {
                    date == null -> ""
                    !ready -> "내일부터 고를 수 있어요."
                    else -> entry.to.mapNotNull { p -> Journal.age(p, date).takeIf { it.isNotEmpty() && date > p.birthday }?.let { "그날 ${p.name} $it" } }.joinToString(", ")
                }
                if (body.isNotEmpty()) Text(body, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodyLarge)
                Text(
                    "봉한 동안 내용은 목록과 찾기에 나오지 않고, 그날 아침에 알려 드려요. 급하면 먼저 뜯을 수도 있어요. 잠금 장치는 아니니 남이 보면 안 되는 글은 더보기에서 앱을 잠가 주세요.",
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft,
                )
            }
        }
        Centered { PrimaryButton("봉하기", { if (date != null) actions.seal(id, date, go::home) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), ready) }
    }
}
