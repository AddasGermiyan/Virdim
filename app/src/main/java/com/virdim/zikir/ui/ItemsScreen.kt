package com.virdim.zikir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.virdim.zikir.data.db.ZikirItem
import com.virdim.zikir.importer.DraftBlock

@Composable
fun ItemsScreen(vm: ReaderViewModel, onBack: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val section by vm.section.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ZikirItem?>(null) }
    var deleting by remember { mutableStateOf<ZikirItem?>(null) }

    Scaffold(
        topBar = {
            BackTopBar("Metinler", onBack) {
                TextButton(onClick = { pasting = true }) { Text("Toplu yapıştır") }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Default.Add, contentDescription = "Metin ekle")
            }
        }
    ) { padding ->
        val list = items ?: return@Scaffold
        if (list.isEmpty()) {
            EmptyState("+ ile tek blok ekleyin veya uzun bir metni toplu yapıştırın.", Modifier.padding(padding))
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(list, key = { _, it -> it.id }) { index, item ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                                listOf(item.arabicText, item.transliteration, item.translation)
                                    .filter { it.isNotBlank() }
                                    .forEach { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            }
                            OverflowMenu(
                                listOf(
                                    MenuAction("Düzenle") { editing = item },
                                    MenuAction("Yukarı taşı", index > 0) { vm.moveItem(item.id, -1) },
                                    MenuAction("Aşağı taşı", index < list.lastIndex) { vm.moveItem(item.id, 1) },
                                    MenuAction("Sil") { deleting = item }
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        BlockDialog("Yeni metin", remember { DraftBlock() }, onSave = { block ->
            section?.let {
                vm.saveItem(
                    ZikirItem(
                        sectionId = it.id,
                        arabicText = block.arabic,
                        transliteration = block.transliteration,
                        translation = block.translation,
                        repeatCount = block.repeatCount
                    )
                )
            }
        }, onDismiss = { creating = false })
    }
    editing?.let { item ->
        val initial = remember(item) {
            DraftBlock(item.arabicText, item.transliteration, item.translation, item.repeatCount)
        }
        BlockDialog("Metni düzenle", initial, onSave = { block ->
            vm.saveItem(
                item.copy(
                    arabicText = block.arabic,
                    transliteration = block.transliteration,
                    translation = block.translation,
                    repeatCount = block.repeatCount
                )
            )
        }, onDismiss = { editing = null })
    }
    deleting?.let { item ->
        ConfirmDialog(
            "Metin silinsin mi?",
            "Bu blok kalıcı olarak silinecek.",
            "Sil",
            onConfirm = { vm.deleteItem(item.id) },
            onDismiss = { deleting = null }
        )
    }
    if (pasting) {
        var text by rememberSaveable { mutableStateOf("") }
        FormDialog(
            "Toplu yapıştır",
            canSave = text.isNotBlank(),
            onSave = { vm.paste(text) },
            onDismiss = { pasting = false }
        ) {
            Text("Blokları boş satır veya --- ile ayırın. Latin satırlar için \"Okunuş:\" ve \"Anlam:\" önekleri kullanın.")
            Field(text, "Metin", { text = it }, minLines = 6)
        }
    }
}
