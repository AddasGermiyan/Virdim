package com.virdim.zikir.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.virdim.zikir.data.Settings
import com.virdim.zikir.data.StepPosition
import com.virdim.zikir.data.db.ZikirItem

/** Tek tek okuma: ekranda yalnızca sıradaki zikir durur. */
@Composable
internal fun StepContent(
    list: List<ZikirItem>,
    position: StepPosition,
    settings: Settings,
    arabicFont: FontFamily,
    modifier: Modifier = Modifier
) {
    val index = position.index.coerceIn(0, list.size)
    // Her zikir en baştan görünsün diye kaydırma konumu zikre özeldir.
    val scroll = remember(index) { ScrollState(0) }
    Column(modifier.fillMaxSize()) {
        LinearProgressIndicator(
            progress = { index.toFloat() / list.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (index < list.size) {
                Text("${index + 1} / ${list.size}", style = MaterialTheme.typography.labelMedium)
                ReadingBlock(list[index], settings, arabicFont)
            } else {
                Text("Tamamlandı", style = MaterialTheme.typography.headlineMedium)
                Text("Bu bölüm bugün okundu olarak işaretlendi.")
            }
        }
    }
}

@Composable
internal fun StepPanel(
    vm: ReaderViewModel,
    list: List<ZikirItem>,
    position: StepPosition,
    settings: Settings,
    moveTo: (StepPosition) -> Unit
) {
    val context = LocalContext.current
    val vibrator = remember { context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator }
    val index = position.index.coerceIn(0, list.size)
    val finished = index == list.size

    fun vibrate(millis: Long) {
        if (settings.vibrate) {
            vibrator.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun goTo(next: Int) {
        moveTo(StepPosition(next))
        if (next == list.size) vm.setRead(true)
    }

    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = {
                    if (finished) {
                        moveTo(StepPosition())
                    } else {
                        val target = list[index].repeatCount.coerceAtLeast(1)
                        val count = position.count + 1
                        if (count < target) {
                            moveTo(StepPosition(index, count))
                            vibrate(25L)
                        } else {
                            goTo(index + 1)
                            vibrate(if (index + 1 == list.size) 500L else 200L)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(96.dp)
            ) {
                val target = if (finished) 1 else list[index].repeatCount
                Text(
                    when {
                        finished -> "Baştan başla"
                        target > 1 -> "${position.count} / $target"
                        else -> "Okudum"
                    },
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { goTo(index - 1) }, enabled = index > 0) { Text("Önceki") }
                TextButton(onClick = { goTo(index + 1) }, enabled = !finished) { Text("Sonraki") }
            }
            TextButton(
                onClick = { vm.updateSettings { it.copy(stepMode = false) } },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Okuma modu: liste")
            }
        }
    }
}
