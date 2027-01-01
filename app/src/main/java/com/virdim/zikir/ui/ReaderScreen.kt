@file:OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)

package com.virdim.zikir.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.data.AppTheme
import com.virdim.zikir.data.Settings
import com.virdim.zikir.data.StepPosition
import com.virdim.zikir.data.db.ZikirItem
import com.virdim.zikir.data.db.ZikirSection
import com.virdim.zikir.ui.theme.rememberArabicFont
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop

@Composable
fun ReaderScreen(vm: ReaderViewModel, onBack: () -> Unit, onEdit: () -> Unit) {
    val section by vm.section.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val font = rememberArabicFont()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var step by remember(today) { mutableStateOf(vm.loadStep(today)) }
    val moveTo: (StepPosition) -> Unit = {
        step = it
        vm.saveStep(today, it)
    }

    val view = LocalView.current
    DisposableEffect(view, settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        topBar = {
            Column {
                BackTopBar(section?.title.orEmpty(), onBack) {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.FormatSize, contentDescription = "Görünüm ayarları")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Metinleri düzenle")
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.showArabic,
                        onClick = { vm.updateSettings { it.copy(showArabic = !it.showArabic) } },
                        label = { Text("Arapça") }
                    )
                    FilterChip(
                        selected = settings.showTransliteration,
                        onClick = { vm.updateSettings { it.copy(showTransliteration = !it.showTransliteration) } },
                        label = { Text("Okunuş") }
                    )
                    FilterChip(
                        selected = settings.showTranslation,
                        onClick = { vm.updateSettings { it.copy(showTranslation = !it.showTranslation) } },
                        label = { Text("Anlam") }
                    )
                }
            }
        },
        bottomBar = {
            section?.let {
                val list = items
                if (settings.stepMode && !list.isNullOrEmpty()) {
                    StepPanel(vm, list, step, settings, moveTo)
                } else {
                    BottomPanel(vm, it, settings, today)
                }
            }
        }
    ) { padding ->
        val current = section
        val list = items
        if (current == null || list == null) return@Scaffold
        if (list.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding)) {
                TextButton(onClick = onEdit, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Metin ekle")
                }
                EmptyState("Bu bölümde henüz metin yok.")
            }
            return@Scaffold
        }

        if (settings.stepMode) {
            StepContent(list, step, settings, font.family, Modifier.padding(padding))
            return@Scaffold
        }

        // Konum yalnızca metinler yüklendikten sonra kurulur; aksi halde liste başa döner.
        val state = remember(current.id) { LazyListState(current.scrollIndex, current.scrollOffset) }
        LaunchedEffect(state) {
            snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
                .drop(1)
                .debounce(300)
                .collect { (index, offset) -> vm.saveScroll(index, offset) }
        }
        DisposableEffect(state) {
            onDispose { vm.saveScroll(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) }
        }

        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            items(list, key = { it.id }) { item -> ReadingBlock(item, settings, font.family) }
        }
    }

    if (showSettings) {
        ReaderSettings(settings, font.name, vm::updateSettings) { showSettings = false }
    }
}

@Composable
internal fun ReadingBlock(item: ZikirItem, settings: Settings, arabicFont: FontFamily) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (item.repeatCount > 1) {
            Text(
                "${item.repeatCount} defa",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        var shown = false
        if (settings.showArabic && item.arabicText.isNotBlank()) {
            shown = true
            Text(
                item.arabicText,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    fontFamily = arabicFont,
                    fontSize = settings.arabicSize.sp,
                    // Harekelerin kesilmemesi için Arapça satır aralığı biraz daha geniştir.
                    lineHeight = (settings.arabicSize * (settings.lineSpacing + 0.3f)).sp,
                    textDirection = TextDirection.Rtl,
                    textAlign = TextAlign.Right,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
        }
        if (settings.showTransliteration && item.transliteration.isNotBlank()) {
            shown = true
            Text(
                item.transliteration,
                fontStyle = FontStyle.Italic,
                fontSize = settings.textSize.sp,
                lineHeight = (settings.textSize * settings.lineSpacing).sp
            )
        }
        if (settings.showTranslation && item.translation.isNotBlank()) {
            shown = true
            Text(
                item.translation,
                fontSize = settings.textSize.sp,
                lineHeight = (settings.textSize * settings.lineSpacing).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!shown) {
            Text("Bu blokta seçili katman yok.", style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider()
    }
}

@Composable
private fun BottomPanel(vm: ReaderViewModel, section: ZikirSection, settings: Settings, today: String) {
    val context = LocalContext.current
    val vibrator = remember { context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator }
    val count = section.countOn(today)
    val read = section.isReadOn(today)
    var editTarget by rememberSaveable { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (settings.counterVisible) {
                Button(
                    onClick = {
                        vm.increment()
                        if (settings.vibrate) {
                            val reached = count + 1 == section.targetCount
                            vibrator.vibrate(
                                VibrationEffect.createOneShot(
                                    if (reached) 500L else 25L,
                                    VibrationEffect.DEFAULT_AMPLITUDE
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                ) {
                    val target = if (section.targetCount > 0) " / ${section.targetCount}" else ""
                    Text("$count$target", style = MaterialTheme.typography.displaySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { editTarget = true }) { Text("Hedef belirle") }
                    TextButton(onClick = { vm.resetCount() }) { Text("Sayacı sıfırla") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { vm.updateSettings { it.copy(counterVisible = !it.counterVisible) } }) {
                    Icon(
                        if (settings.counterVisible) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = null
                    )
                    Text(if (settings.counterVisible) "Gizle" else "Tesbih ($count)")
                }
                FilledTonalButton(
                    onClick = { vm.setRead(!read) },
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    colors = if (read) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
                ) {
                    Text(if (read) "✓ Bugün okundu" else "Bugün Okundu İşaretle")
                }
            }
            TextButton(
                onClick = { vm.updateSettings { it.copy(stepMode = true) } },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Okuma modu: tek tek")
            }
        }
    }

    if (editTarget) {
        var target by rememberSaveable {
            mutableStateOf(section.targetCount.takeIf { it > 0 }?.toString().orEmpty())
        }
        FormDialog(
            "Hedef tekrar",
            canSave = true,
            onSave = { vm.setTarget(target.toIntOrNull() ?: 0) },
            onDismiss = { editTarget = false }
        ) {
            Field(target, "Sayı (boş: hedef yok)", { target = it.filter(Char::isDigit).take(7) }, number = true)
        }
    }
}

@Composable
private fun ReaderSettings(
    settings: Settings,
    fontName: String?,
    update: ((Settings) -> Settings) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tamam") } },
        title = { Text("Görünüm") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    Text("Arapça yazı boyutu: ${settings.arabicSize.toInt()}")
                    Slider(
                        value = settings.arabicSize,
                        onValueChange = { v -> update { it.copy(arabicSize = v) } },
                        valueRange = 20f..60f
                    )
                    Text("Latin yazı boyutu: ${settings.textSize.toInt()}")
                    Slider(
                        value = settings.textSize,
                        onValueChange = { v -> update { it.copy(textSize = v) } },
                        valueRange = 12f..32f
                    )
                    Text("Satır aralığı: %.1f".format(settings.lineSpacing))
                    Slider(
                        value = settings.lineSpacing,
                        onValueChange = { v -> update { it.copy(lineSpacing = v) } },
                        valueRange = 1.2f..2.4f
                    )
                    SwitchRow("Ekranı açık tut", settings.keepScreenOn) { v ->
                        update { it.copy(keepScreenOn = v) }
                    }
                    SwitchRow("Sayaçta titreşim", settings.vibrate) { v -> update { it.copy(vibrate = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = settings.theme == theme,
                                onClick = { update { it.copy(theme = theme) } },
                                label = { Text(theme.label.substringBefore(' ')) }
                            )
                        }
                    }
                    Text(
                        "Arapça yazı tipi: ${fontName ?: "Sistem"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
