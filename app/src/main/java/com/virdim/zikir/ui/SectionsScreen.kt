package com.virdim.zikir.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.data.db.ZikirSection

@Composable
fun SectionsScreen(vm: SectionsViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val group by vm.group.collectAsStateWithLifecycle()
    val sections by vm.sections.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val counted = group?.isCounted == true
    var creating by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ZikirSection?>(null) }
    var deleting by remember { mutableStateOf<ZikirSection?>(null) }

    Scaffold(
        topBar = { BackTopBar(group?.title.orEmpty(), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Default.Add, contentDescription = "Bölüm ekle")
            }
        }
    ) { padding ->
        val list = sections ?: return@Scaffold
        if (list.isEmpty()) {
            EmptyState(
                if (counted) "Henüz zikir yok.\n+ düğmesiyle zikrin adını ve isterseniz hedef sayısını ekleyin."
                else "Bu başlıkta henüz bölüm yok.\n+ düğmesiyle Sabah, Akşam, Pazartesi gibi bölümler ekleyin.",
                Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(list, key = { _, it -> it.id }) { index, section ->
                    val read = section.isReadOn(today)
                    val count = section.countOn(today)
                    Card(Modifier.fillMaxWidth().animateItem().clickable { onOpen(section.id) }) {
                        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { vm.setRead(section.id, !read) }) {
                                Icon(
                                    if (read) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                                    contentDescription = if (read) "Bugün okundu" else "Okundu işaretle",
                                    tint = if (read) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                            }
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(section.title, style = MaterialTheme.typography.titleMedium)
                                val details = listOfNotNull(
                                    if (read) "Bugün okundu" else null,
                                    when {
                                        section.targetCount > 0 -> "Sayaç: $count / ${section.targetCount}"
                                        count > 0 -> "Sayaç: $count"
                                        else -> null
                                    }
                                )
                                if (details.isNotEmpty()) {
                                    Text(details.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            IconButton(onClick = { vm.move(section.id, -1) }, enabled = index > 0) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı taşı")
                            }
                            IconButton(onClick = { vm.move(section.id, 1) }, enabled = index < list.lastIndex) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı taşı")
                            }
                            OverflowMenu(
                                listOf(
                                    MenuAction("Düzenle") { editing = section },
                                    MenuAction("Sil") { deleting = section }
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        SectionDialog(null, counted, onSave = { t, n -> vm.save(null, t, n) }, onDismiss = { creating = false })
    }
    editing?.let { section ->
        SectionDialog(section, counted, onSave = { t, n -> vm.save(section.id, t, n) }, onDismiss = { editing = null })
    }
    deleting?.let { section ->
        ConfirmDialog(
            "Bölüm silinsin mi?",
            "\"${section.title}\" ve içindeki tüm metinler silinecek.",
            "Sil",
            onConfirm = { vm.delete(section.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun SectionDialog(section: ZikirSection?, counted: Boolean, onSave: (String, Int) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(section?.title.orEmpty()) }
    var target by rememberSaveable {
        mutableStateOf(section?.targetCount?.takeIf { it > 0 }?.toString().orEmpty())
    }
    FormDialog(
        when {
            counted -> if (section == null) "Yeni sayılı zikir" else "Zikri düzenle"
            else -> if (section == null) "Yeni bölüm" else "Bölümü düzenle"
        },
        canSave = title.isNotBlank(),
        onSave = { onSave(title, target.toIntOrNull() ?: 0) },
        onDismiss = onDismiss
    ) {
        Field(title, if (counted) "Zikrin adı" else "Vakit / bölüm adı", { title = it })
        Field(target, "Hedef tekrar (boş: hedef yok)", { target = it.filter(Char::isDigit).take(7) }, number = true)
    }
}
