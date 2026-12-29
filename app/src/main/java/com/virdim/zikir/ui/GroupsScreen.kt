@file:OptIn(ExperimentalMaterial3Api::class)

package com.virdim.zikir.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.data.AppTheme
import com.virdim.zikir.data.SettingsStore
import com.virdim.zikir.data.db.GroupWithProgress
import com.virdim.zikir.data.db.ZikirGroup

private val accents = listOf(0xFF1F6F5B, 0xFF2F5DA8, 0xFF7A4E21, 0xFF8E3B5E, 0xFF5B4B9A, 0xFFB0661A)

@Composable
fun GroupsScreen(
    vm: GroupsViewModel,
    settings: SettingsStore,
    updates: UpdateViewModel,
    onOpen: (Long) -> Unit,
    onImport: () -> Unit,
    onHistory: () -> Unit
) {
    val groups by vm.groups.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<ZikirGroup?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ZikirGroup?>(null) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var tokenDialog by rememberSaveable { mutableStateOf(false) }
    var creatingCounted by rememberSaveable { mutableStateOf(false) }
    var fabMenu by remember { mutableStateOf(false) }

    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { vm.exportTo(it) } }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Virdim") },
                actions = {
                    OverflowMenu(
                        AppTheme.entries.map { theme ->
                            MenuAction("Tema: ${theme.label}") { settings.update { it.copy(theme = theme) } }
                        } + listOf(
                            MenuAction("Okuma geçmişi", onClick = onHistory),
                            MenuAction("Yedek al (JSON)") {
                                export.launch("virdim-yedek-${vm.today.value}.json")
                            },
                            MenuAction("Yedeği geri yükle") { restore.launch(arrayOf("*/*")) },
                            MenuAction("Güncellemeleri denetle") { updates.check() },
                            MenuAction("GitHub anahtarı") { tokenDialog = true }
                        )
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { fabMenu = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Ekle")
                }
                DropdownMenu(expanded = fabMenu, onDismissRequest = { fabMenu = false }) {
                    DropdownMenuItem(text = { Text("Yeni başlık") }, onClick = {
                        fabMenu = false
                        creating = true
                    })
                    DropdownMenuItem(text = { Text("Yeni sayılı zikir başlığı") }, onClick = {
                        fabMenu = false
                        creatingCounted = true
                    })
                    DropdownMenuItem(text = { Text("İçerik içe aktar") }, onClick = {
                        fabMenu = false
                        onImport()
                    })
                }
            }
        }
    ) { padding ->
        val list = groups ?: return@Scaffold
        if (list.isEmpty()) {
            EmptyState(
                "Henüz bir zikir başlığı yok.\nSağ alttaki + düğmesiyle ekleyin veya içe aktarın.",
                Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(list, key = { _, it -> it.group.id }) { index, entry ->
                    GroupCard(
                        entry = entry,
                        onClick = { onOpen(entry.group.id) },
                        actions = listOf(
                            MenuAction("Düzenle") { editing = entry.group },
                            MenuAction("Yukarı taşı", index > 0) { vm.move(entry.group.id, -1) },
                            MenuAction("Aşağı taşı", index < list.lastIndex) { vm.move(entry.group.id, 1) },
                            MenuAction("Sil") { deleting = entry.group }
                        )
                    )
                }
            }
        }
    }

    if (tokenDialog) {
        TokenDialog(updates, onDismiss = { tokenDialog = false })
    }
    if (creating) {
        GroupDialog(null, onSave = { t, d, c -> vm.saveGroup(null, t, d, c) }, onDismiss = { creating = false })
    }
    if (creatingCounted) {
        GroupDialog(
            null,
            newTitle = "Yeni sayılı zikir başlığı",
            onSave = { t, d, c -> vm.saveGroup(null, t, d, c, counted = true) },
            onDismiss = { creatingCounted = false }
        )
    }
    editing?.let { group ->
        GroupDialog(group, onSave = { t, d, c -> vm.saveGroup(group.id, t, d, c) }, onDismiss = { editing = null })
    }
    deleting?.let { group ->
        ConfirmDialog(
            "Başlık silinsin mi?",
            "\"${group.title}\" ve altındaki tüm bölümler kalıcı olarak silinecek.",
            "Sil",
            onConfirm = { vm.delete(group.id) },
            onDismiss = { deleting = null }
        )
    }
    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Yedek nasıl yüklensin?") },
            text = {
                Text("\"Ekle\" mevcut içeriği korur. \"Değiştir\" mevcut tüm başlıkları ve geçmişi silip yedeği yükler.")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.restoreFrom(uri, replace = false)
                    restoreUri = null
                }) { Text("Ekle") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { restoreUri = null }) { Text("Vazgeç") }
                    TextButton(onClick = {
                        vm.restoreFrom(uri, replace = true)
                        restoreUri = null
                    }) { Text("Değiştir") }
                }
            }
        )
    }
}

@Composable
private fun GroupCard(entry: GroupWithProgress, onClick: () -> Unit, actions: List<MenuAction>) {
    val accent = Color(entry.group.accentColor)
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(accent, CircleShape))
                Text(
                    entry.group.title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).padding(start = 12.dp)
                )
                OverflowMenu(actions)
            }
            Column(Modifier.padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry.group.description.isNotBlank()) {
                    Text(entry.group.description, style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    "${entry.sectionCount} ${if (entry.group.isCounted) "sayılı zikir" else "bölüm"} • Bugün ${entry.readCount}/${entry.sectionCount} tamamlandı",
                    style = MaterialTheme.typography.labelLarge
                )
                LinearProgressIndicator(
                    progress = {
                        if (entry.sectionCount == 0) 0f else entry.readCount.toFloat() / entry.sectionCount
                    },
                    color = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun GroupDialog(
    group: ZikirGroup?,
    onSave: (String, String, Long) -> Unit,
    onDismiss: () -> Unit,
    newTitle: String = "Yeni başlık"
) {
    var title by rememberSaveable { mutableStateOf(group?.title.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(group?.description.orEmpty()) }
    var color by rememberSaveable { mutableStateOf(group?.accentColor ?: accents.first()) }
    FormDialog(
        if (group == null) newTitle else "Başlığı düzenle",
        canSave = title.isNotBlank(),
        onSave = { onSave(title, description, color) },
        onDismiss = onDismiss
    ) {
        Field(title, "Başlık", { title = it })
        Field(description, "Açıklama (isteğe bağlı)", { description = it }, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            accents.forEach { value ->
                Box(
                    Modifier
                        .size(32.dp)
                        .background(Color(value), CircleShape)
                        .border(
                            if (value == color) 3.dp else 0.dp,
                            if (value == color) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            CircleShape
                        )
                        .clickable { color = value }
                )
            }
        }
    }
}
