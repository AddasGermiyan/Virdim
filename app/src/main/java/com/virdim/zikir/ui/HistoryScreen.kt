package com.virdim.zikir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(vm: GroupsViewModel, onBack: () -> Unit) {
    val logs by vm.logs.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val format = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", Locale.forLanguageTag("tr-TR"))
    val days = logs.groupBy { it.date }.toList()
    val weekStart = runCatching { LocalDate.parse(today).minusDays(6).toString() }.getOrDefault(today)
    val lastWeek = days.count { it.first >= weekStart }

    Scaffold(topBar = { BackTopBar("Okuma geçmişi", onBack) }) { padding ->
        if (days.isEmpty()) {
            EmptyState("Henüz okundu olarak işaretlenen bir bölüm yok.", Modifier.padding(padding))
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        "Son 7 günün $lastWeek gününde okuma yaptınız. Toplam ${days.size} gün, ${logs.size} okuma.",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(days, key = { it.first }) { (date, entries) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val label = runCatching { LocalDate.parse(date).format(format) }.getOrDefault(date)
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            entries.forEach {
                                Text("✓ ${it.groupTitle} – ${it.sectionTitle}")
                            }
                        }
                    }
                }
            }
        }
    }
}
