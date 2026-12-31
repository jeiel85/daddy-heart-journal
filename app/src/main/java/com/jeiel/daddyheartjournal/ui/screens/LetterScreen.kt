package com.jeiel.daddyheartjournal.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Entry
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.share.HtmlBook
import com.jeiel.daddyheartjournal.ui.components.AirmailEdge
import com.jeiel.daddyheartjournal.ui.components.AppIcons
import com.jeiel.daddyheartjournal.ui.components.Card
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Confirm
import com.jeiel.daddyheartjournal.ui.components.Envelope
import com.jeiel.daddyheartjournal.ui.components.FullPhoto
import com.jeiel.daddyheartjournal.ui.components.LARGE
import com.jeiel.daddyheartjournal.ui.components.PrimaryButton
import com.jeiel.daddyheartjournal.ui.components.SecondaryButton
import com.jeiel.daddyheartjournal.ui.components.Thumb
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.components.VoiceRow
import com.jeiel.daddyheartjournal.ui.components.ruled
import com.jeiel.daddyheartjournal.ui.theme.LetterText
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.ui.theme.Serif
import com.jeiel.daddyheartjournal.viewmodel.JournalActions
import com.jeiel.daddyheartjournal.voice.Playing
import kotlinx.coroutines.delay

/** 읽는 화면. 봉한 편지면 봉투만 보인다. */
@Composable
fun LetterScreen(journal: Journal, playing: Playing?, actions: JournalActions, go: Navigator, id: Long) {
    val entry = journal.entry(id)
    LaunchedEffect(entry == null) { if (entry == null) { delay(500); go.back() } }
    DisposableEffect(Unit) { onDispose { actions.stopPlaying() } }
    if (entry == null) return
    if (entry.letter.isSealed) SealedView(journal, entry, actions, go) else OpenView(entry, playing, actions, go)
}

@Composable
private fun OpenView(entry: Entry, playing: Playing?, actions: JournalActions, go: Navigator) {
    val ink = LocalInk.current
    val letter = entry.letter
    var menu by rememberSaveable { mutableStateOf(false) }
    var sending by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("", go::back) {
            IconButton({ sending = true }) { Icon(AppIcons.Send, "보내기") }
            IconButton({ go.write(letter.id) }) { Icon(AppIcons.Edit, "고치기") }
            IconButton({ menu = true }) {
                Icon(AppIcons.Dots, "더 하기")
                DropdownMenu(menu, { menu = false }, containerColor = ink.sheet) {
                    DropdownMenuItem({ Text("봉하기") }, { menu = false; go.seal(letter.id) }, leadingIcon = { Icon(AppIcons.Envelope, null) })
                    DropdownMenuItem({ Text("지우기") }, { menu = false; deleting = true }, leadingIcon = { Icon(AppIcons.Trash, null) })
                }
            }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Card {
                    AirmailEdge()
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                        Text(Days.long(letter.date), style = MaterialTheme.typography.bodyMedium, color = ink.soft)
                        HtmlBook.address(entry).takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = ink.soft) }
                        if (letter.title.isNotBlank()) Text(letter.title.trim(), Modifier.padding(top = 14.dp), style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Serif))
                        if (letter.question.isNotBlank()) Text(letter.question, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium, color = ink.blue)
                        if (letter.body.isNotBlank()) {
                            var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
                            SelectionContainer { Text(letter.body.trim(), Modifier.fillMaxWidth().padding(top = 10.dp).ruled(laid, ink.line), style = LetterText, onTextLayout = { laid = it }) }
                        }
                        if (letter.tagList.isNotEmpty()) Text(letter.tagList.joinToString("  ") { "#$it" }, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.bodySmall, color = ink.soft)
                        if (letter.openedOn.isNotEmpty()) Text("${Days.dotted(letter.openedOn)}에 열었어요", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = ink.soft)
                    }
                }
                entry.voices.forEach { v -> VoiceRow(v, playing, { actions.toggle(v) }, { actions.seek(v, it) }) }
                entry.pictures.forEach { p -> FullPhoto(p.file, "사진 크게 보기", Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp)).clickable { shown = p.file }) }
            }
        }
    }
    if (sending) SendDialog(entry, actions) { sending = false }
    if (deleting) Confirm("이 글을 지울까요?", if (entry.voices.isEmpty() && entry.pictures.isEmpty()) "글이 사라져요." else "글과 함께 목소리와 사진도 사라져요.", "지우기", { actions.deleteLetter(letter); go.back() }) { deleting = false }
    shown?.let { file ->
        Dialog({ shown = null }, DialogProperties(usePlatformDefaultWidth = false)) { Thumb(file, "눌러서 닫기", Modifier.fillMaxSize().clickable { shown = null }, LARGE, ContentScale.Fit) }
    }
}

/** 받는 사람에게 이 앱이 없어도 되는 모양으로 건넨다. */
@Composable
private fun SendDialog(entry: Entry, actions: JournalActions, close: () -> Unit) = AlertDialog(
    onDismissRequest = close,
    title = { Text("어떤 모양으로 보낼까요?", style = MaterialTheme.typography.titleLarge) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Send("웹 문서", "글과 사진, 목소리가 파일 하나에 들어 있어요. 앱 없이 눌러서 열어요") { actions.shareHtml(entry.id); close() }
            Send("PDF", if (entry.voices.isEmpty()) "종이로 뽑기 좋아요" else "종이로 뽑기 좋아요. 목소리는 들어가지 않아요") { actions.sharePdf(entry.id); close() }
            entry.voices.forEachIndexed { i, v -> Send(if (entry.voices.size == 1) "목소리만" else "목소리 ${i + 1}만", "녹음 파일, ${Journal.length(v.millis)}") { actions.shareVoice(v); close() } }
        }
    },
    confirmButton = { TextButton(close) { Text("닫기") } },
)

@Composable
private fun Send(title: String, body: String, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
    Icon(AppIcons.Forward, null, Modifier.size(20.dp), tint = LocalInk.current.soft)
}

@Composable
private fun SealedView(journal: Journal, entry: Entry, actions: JournalActions, go: Navigator) {
    val ink = LocalInk.current
    val letter = entry.letter
    val left = Days.between(journal.today, letter.sealedUntil)
    var tearing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopBar("봉한 편지", go::back) { IconButton({ deleting = true }) { Icon(AppIcons.Trash, "지우기") } }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Envelope(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(bottom = 16.dp))
                Text(if (entry.to.isEmpty()) "봉해 둔 편지" else "${entry.names}에게", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Serif), textAlign = TextAlign.Center)
                Text(if (left > 0) "${Days.long(letter.sealedUntil)}에 열어요\n${count(left)}일 남았어요" else "이제 열 수 있어요", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                entry.to.mapNotNull { p -> Journal.age(p, letter.sealedUntil).takeIf { it.isNotEmpty() && letter.sealedUntil > p.birthday }?.let { "그날 ${p.name} ${it}" } }.takeIf { it.isNotEmpty() }
                    ?.let { Text(it.joinToString("\n"), style = MaterialTheme.typography.bodyMedium, color = ink.soft, textAlign = TextAlign.Center) }
                Text("${Days.dotted(letter.date)}에 썼어요", style = MaterialTheme.typography.bodyMedium, color = ink.soft)
                if (left <= 0) PrimaryButton("봉투 열기", { actions.openSeal(letter) }, Modifier.padding(top = 12.dp).widthIn(min = 200.dp))
                else {
                    SecondaryButton("열 날 바꾸기", { go.seal(letter.id) }, Modifier.padding(top = 12.dp).widthIn(min = 200.dp))
                    TextButton({ tearing = true }) { Text("지금 뜯기") }
                }
            }
        }
    }
    if (tearing) Confirm("지금 뜯을까요?", "봉투가 사라지고 보통 글처럼 목록에 나와요. 다시 봉할 수 있어요.", "뜯기", { actions.unseal(letter) }) { tearing = false }
    if (deleting) Confirm("이 편지를 지울까요?", "봉투 안의 글과 사진, 목소리가 사라져요.", "지우기", { actions.deleteLetter(letter); go.back() }) { deleting = false }
}

/** 세 자리마다 쉼표. */
private fun count(n: Int): String = "$n".reversed().chunked(3).joinToString(",").reversed()
