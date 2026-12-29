package com.virdim.zikir.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.importer.DraftBlock
import com.virdim.zikir.importer.DraftSection

@Composable
fun PreviewScreen(vm: ImportViewModel, onBack: () -> Unit, onSaved: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val sections by vm.sections.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Pair<Long, DraftBlock>?>(null) }
    var showLinks by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            vm.savedHandled()
            onSaved()
        }
    }

    Scaffold(
        topBar = { BackTopBar("İçe aktarma önizlemesi", onBack) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.navigationBarsPadding().padding(12.dp)) {
                    if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    state.message?.let { Text(it) }
                    Button(
                        onClick = vm::save,
                        enabled = !state.loading && state.drafts.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Onayla ve kaydet (${state.drafts.sumOf { it.blocks.size }} blok)") }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { Field(state.groupTitle, "Yeni başlığın adı", vm::setGroupTitle) }

            if (state.links.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showLinks = !showLinks }) {
                            Text(
                                if (showLinks) "Alt sayfaları gizle"
                                else "Alt sayfalar (${state.links.size})"
                            )
                        }
                        if (state.selectedLinks.isNotEmpty()) {
                            OutlinedButton(onClick = vm::fetchSelectedLinks, enabled = !state.loading) {
                                Text("Seçilen ${state.selectedLinks.size} sayfayı getir")
                            }
                        }
                    }
                }
                if (showLinks) {
                    items(state.links, key = { "link:" + it.url }) { link ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.toggleLink(link.url) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = link.url in state.selectedLinks,
                                onCheckedChange = { vm.toggleLink(link.url) }
                            )
                            Column {
                                Text(link.title)
                                Text(
                                    link.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (state.drafts.isEmpty()) {
                item { Text("Bu sayfada metin bulunamadı. Alt sayfaları seçin veya tarayıcı yöntemini deneyin.") }
            }

            state.drafts.forEachIndexed { sectionIndex, draft ->
                item(key = "head:${draft.id}") {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    Field(draft.title, "Bölüm / vakit adı", { vm.renameDraft(draft.id, it) })
                                }
                                OverflowMenu(
                                    listOf(
                                        MenuAction("Üstteki bölümle birleştir", sectionIndex > 0) {
                                            vm.mergeDraftUp(draft.id)
                                        },
                                        MenuAction("Okunuş ↔ anlam yer değiştir") { vm.swapLatinLayers(draft.id) },
                                        MenuAction("Bu bölümü çıkar") { vm.removeDraft(draft.id) }
                                    )
                                )
                            }
                            TargetPicker(
                                draft = draft,
                                newGroupName = state.groupTitle,
                                groups = groups.map { it.id to it.title },
                                sections = sections.filter { it.groupId == draft.targetGroupId }
                                    .map { it.id to it.title },
                                onPick = { g, s -> vm.setTarget(draft.id, g, s) }
                            )
                        }
                    }
                }
                items(draft.blocks, key = { "block:${it.id}" }) { block ->
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).clickable { editing = draft.id to block }) {
                                if (block.arabic.isNotBlank()) {
                                    Text(block.arabic, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                if (block.transliteration.isNotBlank()) {
                                    Text("Okunuş: ${block.transliteration}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (block.translation.isNotBlank()) {
                                    Text("Anlam: ${block.translation}", maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OverflowMenu(
                                listOf(
                                    MenuAction("Düzenle") { editing = draft.id to block },
                                    MenuAction("Üsttekiyle birleştir", draft.blocks.first().id != block.id) {
                                        vm.mergeBlockUp(draft.id, block.id)
                                    },
                                    MenuAction("Buradan yeni bölüm başlat", draft.blocks.first().id != block.id) {
                                        vm.splitDraft(draft.id, block.id)
                                    },
                                    MenuAction("Sil") { vm.removeBlock(draft.id, block.id) }
                                )
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    editing?.let { (draftId, block) ->
        BlockDialog("Bloğu düzenle", block, onSave = { vm.replaceBlock(draftId, it) }, onDismiss = { editing = null })
    }
}

@Composable
private fun TargetPicker(
    draft: DraftSection,
    newGroupName: String,
    groups: List<Pair<Long, String>>,
    sections: List<Pair<Long, String>>,
    onPick: (Long?, Long?) -> Unit
) {
    val groupName = groups.firstOrNull { it.first == draft.targetGroupId }?.second
    Choice(
        label = "Başlık: " + (groupName ?: "Yeni – ${newGroupName.ifBlank { "İçe aktarılan" }}"),
        options = listOf<Pair<Long?, String>>(null to "Yeni başlık") + groups,
        onPick = { onPick(it, null) }
    )
    if (groupName != null) {
        val sectionName = sections.firstOrNull { it.first == draft.targetSectionId }?.second
        Choice(
            label = "Bölüm: " + (sectionName ?: "Yeni bölüm"),
            options = listOf<Pair<Long?, String>>(null to "Yeni bölüm") + sections,
            onPick = { onPick(draft.targetGroupId, it) }
        )
    }
}

@Composable
private fun Choice(label: String, options: List<Pair<Long?, String>>, onPick: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    open = false
                    onPick(id)
                })
            }
        }
    }
}
