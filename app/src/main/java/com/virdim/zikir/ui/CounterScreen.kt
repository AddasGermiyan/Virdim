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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.ui.theme.rememberArabicFont

/** Sayılı zikir ekranı: her basışta sayı 1, 2, 3… diye artar. */
@Composable
fun CounterScreen(vm: ReaderViewModel, onBack: () -> Unit, onEdit: () -> Unit) {
    val section by vm.section.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val font = rememberArabicFont()
    val context = LocalContext.current
    val vibrator = remember { context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var editTarget by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(view, settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        topBar = {
            BackTopBar(section?.title.orEmpty(), onBack) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Zikir metnini düzenle")
                }
            }
        }
    ) { padding ->
        val current = section ?: return@Scaffold
        val count = current.countOn(today)
        val target = current.targetCount

        Column(
            Modifier.fillMaxSize().padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(items.orEmpty(), key = { it.id }) { ReadingBlock(it, settings, font.family) }
            }
            if (target > 0) {
                Text(
                    if (count >= target) "Hedef tamamlandı ($target)" else "Hedef: $target",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Button(
                onClick = {
                    val next = count + 1
                    vm.increment()
                    if (next == target) vm.setRead(true)
                    if (settings.vibrate) {
                        vibrator.vibrate(
                            VibrationEffect.createOneShot(
                                if (next == target) 500L else 25L,
                                VibrationEffect.DEFAULT_AMPLITUDE
                            )
                        )
                    }
                },
                shape = CircleShape,
                modifier = Modifier.padding(12.dp).size(220.dp)
            ) {
                Text("$count", fontSize = 56.sp, maxLines = 1)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { editTarget = true }) { Text("Hedef belirle") }
                TextButton(onClick = { confirmReset = true }, enabled = count > 0) { Text("Sıfırla") }
            }
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            "Sayaç sıfırlansın mı?",
            "Bugünkü sayı silinecek.",
            "Sıfırla",
            onConfirm = { vm.resetCount() },
            onDismiss = { confirmReset = false }
        )
    }
    if (editTarget) {
        var value by rememberSaveable {
            mutableStateOf(section?.targetCount?.takeIf { it > 0 }?.toString().orEmpty())
        }
        FormDialog(
            "Hedef sayı",
            canSave = true,
            onSave = { vm.setTarget(value.toIntOrNull() ?: 0) },
            onDismiss = { editTarget = false }
        ) {
            Field(value, "Sayı (boş: hedef yok)", { value = it.filter(Char::isDigit).take(7) }, number = true)
        }
    }
}
