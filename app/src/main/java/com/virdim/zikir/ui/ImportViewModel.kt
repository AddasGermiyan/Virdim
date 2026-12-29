package com.virdim.zikir.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.virdim.zikir.AppContainer
import com.virdim.zikir.importer.DraftBlock
import com.virdim.zikir.importer.DraftSection
import com.virdim.zikir.importer.HtmlExtractor
import com.virdim.zikir.importer.ImportException
import com.virdim.zikir.importer.PageContent
import com.virdim.zikir.importer.PageLink
import com.virdim.zikir.importer.TextBlockParser
import com.virdim.zikir.importer.WebPageFetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

data class ImportState(
    val url: String = WebPageFetcher.DEFAULT_URL,
    val groupTitle: String = "",
    val sourceUrl: String = "",
    val links: List<PageLink> = emptyList(),
    val selectedLinks: Set<String> = emptySet(),
    val drafts: List<DraftSection> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null,
    /** Önizlemeye geçilmesi gerektiğini bildirir. */
    val openPreview: Boolean = false,
    val saved: Boolean = false
)

class ImportViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ImportState())
    val state = _state.asStateFlow()

    private val eager = SharingStarted.WhileSubscribed(5_000)
    val groups = c.repository.groups.stateIn(viewModelScope, eager, emptyList())
    val sections = c.repository.allSections.stateIn(viewModelScope, eager, emptyList())

    fun setUrl(url: String) = _state.update { it.copy(url = url) }
    fun setGroupTitle(title: String) = _state.update { it.copy(groupTitle = title) }
    fun messageShown() = _state.update { it.copy(message = null) }
    fun previewOpened() = _state.update { it.copy(openPreview = false) }
    fun savedHandled() = _state.update { it.copy(saved = false) }

    fun clear() = _state.update { ImportState(url = it.url) }

    fun fetch() = task {
        val page = c.web.fetch(_state.value.url)
        clear()
        addPage(page)
        _state.update { it.copy(openPreview = true) }
    }

    fun fetchSelectedLinks() = task {
        val targets = _state.value.links.filter { it.url in _state.value.selectedLinks }
        var failed = 0
        targets.forEach { link ->
            try {
                val page = c.web.fetch(link.url)
                val drafts = page.sections.map {
                    // Sayfa başlığı altındaki metinler bağlantı adını alır.
                    if (it.title == page.title) it.copy(title = link.title) else it
                }
                _state.update {
                    it.copy(drafts = it.drafts + drafts, selectedLinks = it.selectedLinks - link.url)
                }
            } catch (e: ImportException) {
                failed++
            }
        }
        val done = targets.size - failed
        _state.update {
            it.copy(message = "$done sayfa eklendi." + if (failed > 0) " $failed sayfa alınamadı." else "")
        }
    }

    fun importFile(uri: Uri) = task {
        val content = c.files.import(uri)
        clear()
        _state.update { it.copy(groupTitle = content.title, drafts = content.sections, openPreview = true) }
    }

    fun importText(text: String) {
        val drafts = TextBlockParser.parse(text, "Yeni bölüm")
        clear()
        _state.update {
            if (drafts.isEmpty()) it.copy(message = "İçe aktarılacak metin bulunamadı.")
            else it.copy(groupTitle = "Yeni başlık", drafts = drafts, openPreview = true)
        }
    }

    /** WebView'de o an görünen sayfanın HTML'ini temizleyip taslaklara ekler. */
    fun importHtml(html: String, url: String) = task {
        val page = withContext(Dispatchers.Default) {
            HtmlExtractor.extract(Jsoup.parse(html, url), url)
        }
        if (page.sections.isEmpty()) {
            throw ImportException("Bu sayfada metin bulunamadı. İçerik resim veya PDF olabilir.")
        }
        addPage(page)
        val count = page.sections.sumOf { it.blocks.size }
        _state.update { it.copy(message = "$count metin bloğu eklendi.") }
    }

    private fun addPage(page: PageContent) = _state.update {
        it.copy(
            groupTitle = it.groupTitle.ifBlank { page.title },
            sourceUrl = it.sourceUrl.ifBlank { page.url },
            links = (it.links + page.links).distinctBy { link -> link.url },
            drafts = it.drafts + page.sections
        )
    }

    fun toggleLink(url: String) = _state.update {
        it.copy(selectedLinks = if (url in it.selectedLinks) it.selectedLinks - url else it.selectedLinks + url)
    }

    private fun editDraft(id: Long, change: (DraftSection) -> DraftSection) = _state.update { s ->
        s.copy(drafts = s.drafts.map { if (it.id == id) change(it) else it })
    }

    fun renameDraft(id: Long, title: String) = editDraft(id) { it.copy(title = title) }

    fun setTarget(id: Long, groupId: Long?, sectionId: Long?) =
        editDraft(id) { it.copy(targetGroupId = groupId, targetSectionId = sectionId) }

    fun removeDraft(id: Long) = _state.update { s -> s.copy(drafts = s.drafts.filterNot { it.id == id }) }

    fun mergeDraftUp(id: Long) = _state.update { s ->
        val index = s.drafts.indexOfFirst { it.id == id }
        if (index <= 0) return@update s
        val list = s.drafts.toMutableList()
        val current = list.removeAt(index)
        list[index - 1] = list[index - 1].copy(blocks = list[index - 1].blocks + current.blocks)
        s.copy(drafts = list)
    }

    fun splitDraft(id: Long, blockId: Long) = _state.update { s ->
        val index = s.drafts.indexOfFirst { it.id == id }
        val draft = s.drafts.getOrNull(index) ?: return@update s
        val at = draft.blocks.indexOfFirst { it.id == blockId }
        if (at <= 0) return@update s
        val list = s.drafts.toMutableList()
        list[index] = draft.copy(blocks = draft.blocks.take(at))
        list.add(index + 1, DraftSection(draft.title + " (devam)", draft.blocks.drop(at), draft.targetGroupId))
        s.copy(drafts = list)
    }

    fun replaceBlock(id: Long, block: DraftBlock) =
        editDraft(id) { d -> d.copy(blocks = d.blocks.map { if (it.id == block.id) block else it }) }

    fun removeBlock(id: Long, blockId: Long) =
        editDraft(id) { d -> d.copy(blocks = d.blocks.filterNot { it.id == blockId }) }

    fun mergeBlockUp(id: Long, blockId: Long) = editDraft(id) { d ->
        val index = d.blocks.indexOfFirst { it.id == blockId }
        if (index <= 0) return@editDraft d
        val list = d.blocks.toMutableList()
        val current = list.removeAt(index)
        list[index - 1] = list[index - 1].mergedWith(current)
        d.copy(blocks = list)
    }

    /** Öneksiz Latin metinler anlam sayılır; gerekirse bölümdekilerin tümü okunuşa (veya geri) taşınır. */
    fun swapLatinLayers(id: Long) = editDraft(id) { d ->
        d.copy(blocks = d.blocks.map {
            it.copy(transliteration = it.translation, translation = it.transliteration)
        })
    }

    fun save() = task {
        val s = _state.value
        val count = c.repository.saveDrafts(s.groupTitle.trim(), s.sourceUrl, s.drafts)
        if (count == 0) throw ImportException("Kaydedilecek metin yok.")
        c.repository.refreshDay()
        clear()
        _state.update { it.copy(saved = true) }
    }

    private fun task(block: suspend () -> Unit) {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ImportException) {
                _state.update { it.copy(message = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(message = "İşlem tamamlanamadı.") }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }
}
