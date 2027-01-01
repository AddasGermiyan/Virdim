package com.virdim.zikir.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.virdim.zikir.AppContainer
import com.virdim.zikir.data.Settings
import com.virdim.zikir.data.StepPosition
import com.virdim.zikir.data.db.ZikirItem
import com.virdim.zikir.importer.TextBlockParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val whileVisible = SharingStarted.WhileSubscribed(5_000)

class GroupsViewModel(private val c: AppContainer) : ViewModel() {
    val groups = c.repository.groupsWithProgress.stateIn(viewModelScope, whileVisible, null)
    val logs = c.repository.logs.stateIn(viewModelScope, whileVisible, emptyList())
    val today = c.repository.today

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun messageShown() {
        _message.value = null
    }

    fun saveGroup(id: Long?, title: String, description: String, color: Long, counted: Boolean = false) =
        viewModelScope.launch {
            c.repository.saveGroup(id, title.trim(), description.trim(), color, counted)
        }

    fun delete(id: Long) = viewModelScope.launch { c.repository.deleteGroup(id) }

    fun move(id: Long, delta: Int) = viewModelScope.launch { c.repository.moveGroup(id, delta) }

    fun exportTo(uri: Uri) = run("Yedek kaydedildi.", "Yedek alınamadı.") {
        c.files.writeText(uri, c.backup.export())
    }

    fun restoreFrom(uri: Uri, replace: Boolean) =
        run("Yedek geri yüklendi.", "Yedek geri yüklenemedi. Geçerli bir Virdim yedeği seçin.") {
            c.backup.restore(c.files.readText(uri), replace)
            c.repository.refreshDay()
        }

    private fun run(success: String, failure: String, block: suspend () -> Unit) = viewModelScope.launch {
        _message.value = try {
            block()
            success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failure
        }
    }
}

class SectionsViewModel(private val c: AppContainer, private val groupId: Long) : ViewModel() {
    val group = c.repository.group(groupId).stateIn(viewModelScope, whileVisible, null)
    val sections = c.repository.sections(groupId).stateIn(viewModelScope, whileVisible, null)
    val today = c.repository.today

    fun save(id: Long?, title: String, target: Int) = viewModelScope.launch {
        c.repository.saveSection(groupId, id, title.trim(), target)
    }

    fun delete(id: Long) = viewModelScope.launch { c.repository.deleteSection(id) }

    fun move(id: Long, delta: Int) = viewModelScope.launch { c.repository.moveSection(groupId, id, delta) }

    fun setRead(id: Long, read: Boolean) = viewModelScope.launch { c.repository.setRead(id, read) }
}

/** Okuma ekranı ve blok düzenleme ekranı tarafından kullanılır. */
class ReaderViewModel(private val c: AppContainer, private val sectionId: Long) : ViewModel() {
    val section = c.repository.section(sectionId).stateIn(viewModelScope, whileVisible, null)
    val group = c.repository.groupOfSection(sectionId).stateIn(viewModelScope, whileVisible, null)
    val items = c.repository.items(sectionId).stateIn(viewModelScope, whileVisible, null)
    val today = c.repository.today
    val settings = c.settings.settings

    fun updateSettings(change: (Settings) -> Settings) = c.settings.update(change)

    fun setRead(read: Boolean) = viewModelScope.launch { c.repository.setRead(sectionId, read) }

    fun increment() = viewModelScope.launch { c.repository.increment(sectionId) }

    fun resetCount() = viewModelScope.launch { c.repository.resetCount(sectionId) }

    fun setTarget(target: Int) = viewModelScope.launch {
        val current = section.value ?: return@launch
        c.repository.saveSection(current.groupId, current.id, current.title, target)
    }

    fun saveScroll(index: Int, offset: Int) = c.repository.saveScroll(sectionId, index, offset)

    fun loadStep(day: String) = c.settings.step(sectionId, day)

    fun saveStep(day: String, position: StepPosition) = c.settings.saveStep(sectionId, day, position)

    fun saveItem(item: ZikirItem) = viewModelScope.launch { c.repository.saveItem(item) }

    fun paste(text: String) = viewModelScope.launch {
        val blocks = TextBlockParser.parse(text, "").flatMap { it.blocks }
        c.repository.addItems(
            sectionId,
            blocks.map {
                ZikirItem(
                    sectionId = sectionId,
                    arabicText = it.arabic,
                    transliteration = it.transliteration,
                    translation = it.translation,
                    repeatCount = it.repeatCount
                )
            }
        )
    }

    fun deleteItem(id: Long) = viewModelScope.launch { c.repository.deleteItem(id) }

    fun moveItem(id: Long, delta: Int) = viewModelScope.launch { c.repository.moveItem(sectionId, id, delta) }
}
