package com.jeiel.daddyheartjournal.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.jeiel.daddyheartjournal.AppLock
import com.jeiel.daddyheartjournal.BuildConfig
import com.jeiel.daddyheartjournal.data.Settings
import com.jeiel.daddyheartjournal.data.ThemeMode
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.ui.components.AppIcons
import com.jeiel.daddyheartjournal.ui.components.Card
import com.jeiel.daddyheartjournal.ui.components.Centered
import com.jeiel.daddyheartjournal.ui.components.Choices
import com.jeiel.daddyheartjournal.ui.components.Confirm
import com.jeiel.daddyheartjournal.ui.components.Line
import com.jeiel.daddyheartjournal.ui.components.SectionTitle
import com.jeiel.daddyheartjournal.ui.components.Toggle
import com.jeiel.daddyheartjournal.ui.components.TopBar
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.viewmodel.JournalActions

private val WEEKDAYS = listOf("일", "월", "화", "수", "목", "금", "토")

@Composable
fun MoreScreen(journal: Journal, settings: Settings, actions: JournalActions, go: Navigator, createBackup: () -> Unit, openBackup: () -> Unit) {
    val context = LocalContext.current
    var clearing by rememberSaveable { mutableStateOf(false) }
    val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    Column(Modifier.fillMaxSize()) {
        TopBar("더보기")
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                Group {
                    Item("받는 사람", if (journal.people.isEmpty()) "글을 받을 사람과 생일을 적어요" else journal.people.joinToString(", ") { it.name }) { go.people() }
                    Line()
                    Item("한 권으로 묶기", "앱 없이도 읽고 들을 수 있는 파일로 내보내요") { go.book() }
                }

                SectionTitle("백업")
                Group {
                    Item("백업 파일 만들기", backupStatus(journal, settings), onClick = createBackup)
                    Line()
                    Item("백업 파일로 되살리기", "새 휴대폰으로 옮길 때도 써요", onClick = openBackup)
                }

                SectionTitle("잠금")
                Group {
                    Toggle("앱 잠그기", "휴대폰의 지문이나 PIN으로 열어요. 켜면 화면 갈무리도 막아요", settings.appLock, Modifier.padding(horizontal = 16.dp)) { on ->
                        if (on && !AppLock.available(context)) actions.notify("먼저 휴대폰의 화면 잠금을 켜 주세요") else actions.updateSettings { it.copy(appLock = on) }
                    }
                }

                SectionTitle("알림")
                Group {
                    if (!notificationsOn) {
                        Item("휴대폰 설정에서 알림이 꺼져 있어요", "눌러서 켜기") {
                            val intent = Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            runCatching { context.startActivity(intent) }.onFailure { actions.notify("설정을 열지 못했어요") }
                        }
                        Line()
                    }
                    Toggle("생일 일주일 전에 알리기", "편지를 쓸 시간을 드려요", settings.birthdayRemind, Modifier.padding(horizontal = 16.dp)) { on -> actions.updateSettings { it.copy(birthdayRemind = on) } }
                    Line()
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("매주 쓰라고 알리기", style = MaterialTheme.typography.bodyLarge)
                        Text("고른 요일 저녁 8시 반쯤 알려요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                        Choices(listOf("안 함") + WEEKDAYS, if (settings.weekly < 0) "안 함" else WEEKDAYS[settings.weekly], { label -> actions.updateSettings { it.copy(weekly = WEEKDAYS.indexOf(label)) } })
                    }
                }

                SectionTitle("화면")
                Group {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("밝기", style = MaterialTheme.typography.bodyLarge)
                        val modes = listOf(ThemeMode.SYSTEM to "휴대폰 설정대로", ThemeMode.LIGHT to "밝게", ThemeMode.DARK to "어둡게")
                        Choices(modes.map { it.second }, modes.first { it.first == settings.theme }.second, { label -> actions.updateSettings { it.copy(theme = modes.first { m -> m.second == label }.first) } })
                    }
                }

                SectionTitle("정보")
                Group {
                    Item("모두 지우기", "글 ${journal.entries.size}편, 목소리 ${journal.data.voices.size}개, 사진 ${journal.data.pictures.size}장") { clearing = true }
                    Line()
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("버전 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "글과 사진, 목소리는 이 휴대폰에만 저장되고, 이 앱은 인터넷을 쓰지 않아요. 앱을 지우면 함께 사라지니 백업 파일을 다른 곳에 따로 두세요. 백업과 내보낸 파일에는 암호가 걸려 있지 않아요.\n\n글꼴: Pretendard, 본명조 (SIL Open Font License 1.1)",
                            style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft,
                        )
                    }
                }
            }
        }
    }
    if (clearing) Confirm("모두 지울까요?", "글과 사진, 목소리, 받는 사람이 모두 사라지고 되돌릴 수 없어요. 남겨 두려면 먼저 백업 파일을 만들어 주세요.", "모두 지우기", actions::clearAll) { clearing = false }
}

private fun backupStatus(journal: Journal, settings: Settings): String {
    if (settings.lastBackupAt == 0L) return "사진과 목소리까지 파일 하나에 담아요. 아직 만든 적이 없어요"
    val days = Days.between(Days.ofMillis(settings.lastBackupAt), journal.today)
    return "마지막 백업 " + (if (days <= 0) "오늘" else "${days}일 전") + if (settings.needsBackup) ". 그 뒤로 바뀐 것이 있어요" else ""
}

@Composable
private fun Group(content: @Composable () -> Unit) = Card(Modifier.padding(horizontal = 16.dp)) { content() }

@Composable
private fun Item(title: String, detail: String, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = ink.soft)
        }
        Icon(AppIcons.Forward, null, tint = ink.soft)
    }
}
