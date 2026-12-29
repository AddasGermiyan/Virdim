package com.virdim.zikir.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.importer.WebPageFetcher

@Composable
fun ImportScreen(vm: ImportViewModel, onBack: () -> Unit, onPreview: () -> Unit, onBrowser: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var pasting by rememberSaveable { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importFile(it) }
    }

    LaunchedEffect(state.openPreview) {
        if (state.openPreview) {
            vm.previewOpened()
            onPreview()
        }
    }

    Scaffold(topBar = { BackTopBar("İçerik içe aktar", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Text("Web sayfasından", style = MaterialTheme.typography.titleMedium)
            Field(state.url, "Adres (URL)", vm::setUrl)
            TextButton(onClick = { vm.setUrl(WebPageFetcher.DEFAULT_URL) }) { Text("Hızlı kısayol: Delâil (tr)") }
            Button(
                onClick = vm::fetch,
                enabled = !state.loading && state.url.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Sayfayı getir") }
            OutlinedButton(
                onClick = {
                    vm.clear()
                    onBrowser()
                },
                enabled = state.url.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Tarayıcıda aç (JavaScript'li sayfalar için)") }

            HorizontalDivider()
            Text("Cihazdan", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Dosya seç (.txt, .json, .html)")
            }
            OutlinedButton(onClick = { pasting = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Metin yapıştır")
            }
            if (state.drafts.isNotEmpty()) {
                TextButton(onClick = onPreview) { Text("Bekleyen önizlemeye dön") }
            }
        }
    }

    if (pasting) {
        var text by rememberSaveable { mutableStateOf("") }
        FormDialog(
            "Metin yapıştır",
            canSave = text.isNotBlank(),
            onSave = { vm.importText(text) },
            onDismiss = { pasting = false }
        ) {
            Text("\"# Sabah\" satırı yeni bölüm başlatır. Blokları boş satır veya --- ile ayırın.")
            Field(text, "Metin", { text = it }, minLines = 6)
        }
    }
}
