package com.jeiel.daddyheartjournal.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jeiel.daddyheartjournal.domain.DateInput
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Entry
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.ui.components.AppIcons
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Choice
import com.jeiel.daddyheartjournal.ui.components.Confirm
import com.jeiel.daddyheartjournal.ui.components.DateField
import com.jeiel.daddyheartjournal.ui.components.Line
import com.jeiel.daddyheartjournal.ui.components.LineField
import com.jeiel.daddyheartjournal.ui.components.PrimaryButton
import com.jeiel.daddyheartjournal.ui.components.SecondaryButton
import com.jeiel.daddyheartjournal.ui.components.Thumb
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.components.VoiceRow
import com.jeiel.daddyheartjournal.ui.components.Waveform
import com.jeiel.daddyheartjournal.ui.components.ruled
import com.jeiel.daddyheartjournal.ui.theme.LetterText
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.viewmodel.JournalActions
import com.jeiel.daddyheartjournal.viewmodel.Recording
import com.jeiel.daddyheartjournal.voice.Playing
import kotlinx.coroutines.delay

private const val MAX_PICTURES = 20

/** 쓰는 화면. 저장 단추가 없다. 쓰는 대로 저장하고, 아무것도 적지 않고 나가면 남기지 않는다. */
@Composable
fun WriteScreen(journal: Journal, recording: Recording?, playing: Playing?, actions: JournalActions, go: Navigator, id: Long, record: Boolean) {
    val entry = journal.entry(id)
    // 막 만든 글은 조금 뒤에 목록에 나타난다. 기다려도 없으면 지워진 글이다.
    LaunchedEffect(entry == null) { if (entry == null) { delay(2_000); go.back() } }
    if (entry != null) Editor(journal, entry, recording?.takeIf { it.letterId == id }, playing, actions, go, record)
}

@Composable
private fun Editor(journal: Journal, entry: Entry, recording: Recording?, playing: Playing?, actions: JournalActions, go: Navigator, record: Boolean) {
    val ink = LocalInk.current
    val context = LocalContext.current
    val letter = entry.letter
    val id = letter.id
    var title by rememberSaveable { mutableStateOf(letter.title) }
    var body by rememberSaveable { mutableStateOf(letter.body) }
    var date by rememberSaveable { mutableStateOf(Days.dotted(letter.date)) }
    var tags by rememberSaveable { mutableStateOf(letter.tags) }
    var dropping by rememberSaveable { mutableStateOf(false) }

    val save by rememberUpdatedState { if (title != letter.title || body != letter.body) actions.saveText(id, title, body); if (tags != letter.tags) actions.setTags(id, tags) }
    LaunchedEffect(title, body, tags) { delay(600); save() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { save() }
    DisposableEffect(Unit) { onDispose { save() } }
    LaunchedEffect(date) { DateInput.parseLoose(date, journal.today)?.let { if (it != letter.date) actions.setDate(id, it) } }
    fun exit() { actions.leave(id, title, body); go.back() }
    BackHandler { exit() }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) actions.startRecording(id) else actions.notify("마이크를 허락해야 말로 남길 수 있어요. 휴대폰 설정의 앱 권한에서 켤 수 있어요")
    }
    fun speak() { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) actions.startRecording(id) else askMic.launch(Manifest.permission.RECORD_AUDIO) }
    var started by rememberSaveable { mutableStateOf(!record) }
    LaunchedEffect(Unit) { if (!started) { started = true; speak() } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICTURES)) { if (it.isNotEmpty()) actions.addPictures(id, it.take(MAX_PICTURES)) }

    Column(Modifier.fillMaxSize()) {
        TopBar(if (letter.date == journal.today) "오늘" else Days.dotted(letter.date), ::exit) { TextButton(::exit) { Text("다 썼어요", style = MaterialTheme.typography.labelLarge) } }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val chosen = entry.to.map { it.id }.toSet()
                    journal.people.forEach { p -> Choice(p.name, p.id in chosen, { actions.setPeople(id, if (p.id in chosen) chosen - p.id else chosen + p.id) }, multiple = true) }
                    TextButton({ go.person(letterId = id) }) { Icon(AppIcons.Plus, null, Modifier.padding(end = 4.dp).size(18.dp)); Text(if (journal.people.isEmpty()) "받을 사람" else "사람") }
                }
                if (letter.question.isNotEmpty()) Row(Modifier.padding(start = 20.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(letter.question, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = ink.blue)
                    IconButton({ actions.clearQuestion(id) }) { Icon(AppIcons.Close, "질문 빼기", tint = ink.soft) }
                }
                PlainField(title, { title = it }, "제목 (없어도 돼요)", MaterialTheme.typography.titleLarge, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp), single = true)
                PlainField(
                    body, { body = it }, if (letter.question.isEmpty()) "하고 싶은 말을 적어 주세요" else "답을 적어 주세요", LetterText,
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), Modifier.heightIn(min = 34.dp * 7), ruled = true,
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    entry.voices.forEach { v -> VoiceRow(v, playing, { actions.toggle(v) }, { actions.seek(v, it) }) { IconButton({ actions.deleteVoice(v) }) { Icon(AppIcons.Trash, "녹음 지우기", tint = ink.soft) } } }
                }
                if (entry.pictures.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    entry.pictures.forEach { p ->
                        Box {
                            Thumb(p.file, "넣은 사진", Modifier.size(112.dp).clip(RoundedCornerShape(8.dp)))
                            IconButton({ actions.deletePicture(p) }, Modifier.align(Alignment.TopEnd)) { Icon(AppIcons.Close, "사진 빼기", Modifier.clip(CircleShape).background(ink.sheet).padding(4.dp).size(16.dp)) }
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 4.dp, vertical = 12.dp)) {
                    DateField(date, { date = it }, journal.today, label = "쓴 날")
                    LineField(tags, { tags = it }, "꼬리표", placeholder = "예: 여행 할머니댁", help = "빈칸으로 나눠요. 나중에 찾을 때 써요")
                }
            }
        }
        Line()
        Centered {
            if (recording != null) RecordPanel(recording, actions) { dropping = true }
            else Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Tool(AppIcons.Mic, "말로 남기기", ::speak)
                Tool(AppIcons.Picture, "사진") { runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.onFailure { actions.notify("사진을 고르는 앱이 없어요") } }
                Tool(AppIcons.Envelope, "봉하기") {
                    if (title.isBlank() && body.isBlank() && entry.voices.isEmpty() && entry.pictures.isEmpty()) actions.notify("무엇이든 남긴 뒤에 봉할 수 있어요") else { save(); go.seal(id) }
                }
            }
        }
    }
    if (dropping) Confirm("녹음을 버릴까요?", "지금까지 말한 것이 사라지고 되돌릴 수 없어요.", "버리기", actions::dropRecording) { dropping = false }
}

@Composable
private fun PlainField(value: String, onChange: (String) -> Unit, hint: String, style: TextStyle, modifier: Modifier, inner: Modifier = Modifier, single: Boolean = false, ruled: Boolean = false) {
    val ink = LocalInk.current
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicTextField(
        value, onChange, modifier.fillMaxWidth().semantics { contentDescription = hint }, textStyle = style.copy(color = ink.ink), singleLine = single, cursorBrush = SolidColor(ink.ink),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), onTextLayout = { laid = it },
    ) { field -> Box(inner.fillMaxWidth().then(if (ruled) Modifier.ruled(laid, ink.line) else Modifier)) { if (value.isEmpty()) Text(hint, style = style, color = ink.soft); field() } }
}

@Composable
private fun Tool(icon: ImageVector, label: String, onClick: () -> Unit) = TextButton(onClick, Modifier.heightIn(min = 52.dp)) {
    Icon(icon, null, Modifier.padding(end = 6.dp).size(20.dp))
    Text(label, style = MaterialTheme.typography.titleSmall)
}

/** 녹음하는 동안 아래에 붙는 판. 화면이 꺼지지 않게 한다. */
@Composable
fun RecordPanel(recording: Recording, actions: JournalActions, onDrop: () -> Unit) {
    val ink = LocalInk.current
    val view = LocalView.current
    DisposableEffect(recording.paused) { view.keepScreenOn = !recording.paused; onDispose { view.keepScreenOn = false } }
    val levels = remember(recording.levels) { List((60 - recording.levels.size).coerceAtLeast(0)) { 0 } + recording.levels.takeLast(60) }
    Column(Modifier.fillMaxWidth().background(ink.sheet).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(12.dp).clip(CircleShape).then(if (recording.paused) Modifier.border(2.dp, ink.soft, CircleShape) else Modifier.background(ink.seal)))
            Text(if (recording.paused) "잠시 멈춤" else "녹음 중", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = if (recording.paused) ink.soft else ink.seal)
            Text(Journal.length(recording.millis), style = MaterialTheme.typography.headlineSmall)
        }
        Waveform(levels, 1f, Modifier.fillMaxWidth().height(44.dp), color = if (recording.paused) ink.soft else ink.seal)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onDrop, Modifier.heightIn(min = 52.dp)) { Text("버리기", style = MaterialTheme.typography.titleSmall) }
            SecondaryButton(if (recording.paused) "이어서" else "멈춤", if (recording.paused) actions::resumeRecording else actions::pauseRecording, Modifier.weight(1f))
            PrimaryButton("끝내기", actions::finishRecording, Modifier.weight(1f))
        }
    }
}
