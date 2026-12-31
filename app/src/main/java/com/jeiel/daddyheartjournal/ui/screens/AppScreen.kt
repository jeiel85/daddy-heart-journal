package com.jeiel.daddyheartjournal.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jeiel.daddyheartjournal.AppLock
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.notification.Reminders
import com.jeiel.daddyheartjournal.ui.components.AppIcons
import com.jeiel.daddyheartjournal.ui.components.Confirm
import com.jeiel.daddyheartjournal.ui.components.LocalPhotos
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.viewmodel.JournalViewModel
import com.jeiel.daddyheartjournal.viewmodel.Share
import kotlinx.coroutines.flow.collectLatest

@Composable
fun AppScreen(vm: JournalViewModel) = CompositionLocalProvider(LocalPhotos provides vm.photos) {
    val loaded by vm.journal.collectAsStateWithLifecycle()
    val journal = loaded ?: return@CompositionLocalProvider
    val settings by vm.settings.collectAsStateWithLifecycle()
    val restore by vm.restoreRequest.collectAsStateWithLifecycle()
    val recording by vm.recording.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val recordRequest by vm.recordRequest.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val go = remember(nav) { Navigator(nav) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    // 저장할 자리를 고르는 동안 기억해 둘 책의 내용.
    var bookPerson by rememberSaveable { mutableLongStateOf(0) }
    var bookSealed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // 앞 알림이 끝나기를 기다리지 않고 바로 새 것으로 바꾼다.
        vm.notices.collectLatest { notice ->
            var undone = false
            try {
                val result = snackbar.showSnackbar(notice.text, if (notice.undo == null) null else "되돌리기", duration = if (notice.undo == null) SnackbarDuration.Short else SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) { undone = true; notice.undo?.invoke() }
            } finally {
                if (!undone) notice.gone?.invoke()
            }
        }
    }
    LaunchedEffect(Unit) { vm.shares.collect { share -> runCatching { context.send(share) }.onFailure { vm.notify("보낼 앱을 열지 못했어요") } } }

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(vm::createBackup) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::openBackup) }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> uri?.let { vm.exportZip(it, bookPerson, bookSealed) } }
    val exportPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { vm.exportPdf(it, bookPerson, bookSealed) } }
    fun launch(action: () -> Unit) { runCatching(action).onFailure { vm.notify("파일을 고르는 앱이 없어요") } }
    fun bookName(personId: Long) = (journal.person(personId)?.let { "${it.name}에게" } ?: "아빠의 기록장") + " ${Days.today()}"
    AskNotifications(Reminders.needed(journal.data, settings))

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tab = Tab.entries.firstOrNull { it.route == route }
    // 아이콘을 길게 눌러 '말로 남기기'를 골랐을 때. 이미 녹음하고 있으면 그대로 둔다.
    LaunchedEffect(recordRequest, route != null) {
        if (recordRequest && route != null) {
            vm.recordRequest.value = false
            if (recording == null) vm.newLetter("", null) { go.write(it, record = true) }
        }
    }
    Scaffold(
        containerColor = LocalInk.current.paper,
        // 아래쪽 단추를 가리지 않게 그 위에 띄운다.
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 72.dp)) },
        bottomBar = { if (tab != null) Tabs(tab, journal.arrived.size, go::tab) },
    ) { padding ->
        NavHost(
            nav, Tab.LETTERS.route, Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize(),
            enterTransition = { if (targetState.destination.route in TAB_ROUTES) EnterTransition.None else fadeIn() },
            exitTransition = { if (targetState.destination.route in TAB_ROUTES) ExitTransition.None else fadeOut() },
        ) {
            composable(Tab.LETTERS.route) { LettersScreen(journal, vm, go, settings.appLock && !AppLock.available(context)) }
            composable(Tab.QUESTIONS.route) { QuestionsScreen(journal, vm, go) }
            composable(Tab.SEALED.route) { SealedScreen(journal, go) }
            composable(Tab.MORE.route) {
                MoreScreen(journal, settings, vm, go, { launch { createBackup.launch("아빠의 기록장 백업 ${Days.today()}.zip") } }, { launch { openBackup.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) } })
            }
            composable("write/{id}?record={record}", listOf(id("id"), navArgument("record") { type = NavType.BoolType; defaultValue = false })) {
                WriteScreen(journal, recording, playing, vm, go, it.id("id"), it.arguments?.getBoolean("record") ?: false)
            }
            composable("letter/{id}", listOf(id("id"))) { LetterScreen(journal, playing, vm, go, it.id("id")) }
            composable("seal/{id}", listOf(id("id"))) { SealScreen(journal, vm, go, it.id("id")) }
            composable("people") { PeopleScreen(journal, go) }
            composable("person/{id}?letter={letter}", listOf(id("id"), id("letter"))) { PersonScreen(journal, vm, go, it.id("id"), it.id("letter")) }
            composable("book") {
                BookScreen(
                    journal, go,
                    { person, sealed -> bookPerson = person; bookSealed = sealed; launch { exportZip.launch("${bookName(person)}.zip") } },
                    { person, sealed -> bookPerson = person; bookSealed = sealed; launch { exportPdf.launch("${bookName(person)}.pdf") } },
                )
            }
        }
    }

    restore?.let { r ->
        Confirm(
            "이 백업으로 되살릴까요?",
            "${r.name}\n글 ${r.data.letters.size}편, 목소리 ${r.data.voices.size}개, 사진 ${r.data.pictures.size}장\n\n" +
                if (journal.data.isEmpty) "지금 기록은 비어 있어요." else "지금 있는 글 ${journal.entries.size}편은 사라지고 되돌릴 수 없어요. 남겨 두려면 먼저 백업 파일을 만들어 주세요.",
            "되살리기", vm::confirmRestore, vm::cancelRestore,
        )
    }
}

private val TAB_ROUTES = Tab.entries.map { it.route }
private fun id(name: String) = navArgument(name) { type = NavType.LongType; defaultValue = 0L }
private fun NavBackStackEntry.id(name: String) = arguments?.getLong(name) ?: 0L

private fun Context.send(share: Share) {
    val uri = FileProvider.getUriForFile(this, "$packageName.share", share.file)
    val intent = Intent(Intent.ACTION_SEND).setType(share.type).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TITLE, share.file.name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newRawUri(share.file.name, uri)
    startActivity(Intent.createChooser(intent, null))
}

@Composable
fun Tabs(selected: Tab, arrived: Int, onSelect: (Tab) -> Unit) {
    val ink = LocalInk.current
    Column {
        HorizontalDivider(color = ink.line)
        NavigationBar(containerColor = ink.paper, tonalElevation = 0.dp) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    tab == selected, { onSelect(tab) },
                    icon = { Icon(when (tab) { Tab.LETTERS -> AppIcons.Letters; Tab.QUESTIONS -> AppIcons.Question; Tab.SEALED -> AppIcons.Envelope; Tab.MORE -> AppIcons.More }, null) },
                    label = { Text(if (tab == Tab.SEALED && arrived > 0) "열 편지 $arrived" else tab.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ink.ink, selectedTextColor = ink.ink, indicatorColor = ink.fill, unselectedIconColor = ink.soft, unselectedTextColor = ink.soft,
                    ),
                )
            }
        }
    }
}

/** 알릴 것이 처음 생겼을 때 한 번만 묻는다. 켜자마자 묻지 않는다. */
@Composable
private fun AskNotifications(needed: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(needed) {
        // 이미 허용했거나 두 번 거절한 기기에서는 시스템이 창을 띄우지 않고 바로 답한다.
        if (needed && !asked) { asked = true; ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}
